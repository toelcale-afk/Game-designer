package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analysis.GenogramAnalyzer
import com.example.data.GenogramRepository
import com.example.data.LocalSessionStorage
import com.example.data.PersistedWorkspaceSnapshot
import com.example.layout.AutoLayoutEngine
import com.example.layout.GenogramLayoutResult
import com.example.model.ClinicalInsight
import com.example.model.EcoMapNode
import com.example.model.EmotionalRelationship
import com.example.model.FamilyUnion
import com.example.model.GenogramCase
import com.example.model.Person
import com.example.ui.questionnaire.InterviewDraftState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class WorkspaceTab(val label: String) {
    GENOGRAM("Genogram"),
    ECO_MAP("Eco-Map"),
    ASSESSMENT("Assessment")
}

class GenogramViewModel(
    val repository: GenogramRepository = GenogramRepository(),
    private val storageFile: File? = null
) : ViewModel() {

    val cases: StateFlow<List<GenogramCase>> = repository.cases
    val activeCaseId: StateFlow<String> = repository.activeCaseId

    // Current active case
    private val _currentCase = MutableStateFlow<GenogramCase>(repository.getActiveCase() ?: GenogramCase(title = "Default", clientCode = "CL-01"))
    val currentCase: StateFlow<GenogramCase> = _currentCase.asStateFlow()

    // Layout result derived from current case
    private val _layoutResult = MutableStateFlow<GenogramLayoutResult>(
        AutoLayoutEngine.calculateLayout(_currentCase.value)
    )
    val layoutResult: StateFlow<GenogramLayoutResult> = _layoutResult.asStateFlow()

    // Clinical Insights
    private val _insights = MutableStateFlow<List<ClinicalInsight>>(
        GenogramAnalyzer.analyzeCase(_currentCase.value)
    )
    val insights: StateFlow<List<ClinicalInsight>> = _insights.asStateFlow()

    // Selection & UI Sheet states
    private val _selectedPersonId = MutableStateFlow<String?>(null)
    val selectedPersonId: StateFlow<String?> = _selectedPersonId.asStateFlow()

    private val _selectedRelationshipId = MutableStateFlow<String?>(null)
    val selectedRelationshipId: StateFlow<String?> = _selectedRelationshipId.asStateFlow()

    // Active editor workspace tab (Genogram, Eco-Map, Biopsychosocial Assessment)
    private val _activeWorkspaceTab = MutableStateFlow(WorkspaceTab.GENOGRAM)
    val activeWorkspaceTab: StateFlow<WorkspaceTab> = _activeWorkspaceTab.asStateFlow()

    // Start directly on the Guided Biopsychosocial Assessment (blank, no examples)
    private val _showWalkthrough = MutableStateFlow(true)
    val showWalkthrough: StateFlow<Boolean> = _showWalkthrough.asStateFlow()

    // In-progress guided interview draft preserved across Genogram/Eco-Map shortcuts
    private val _interviewDraft = MutableStateFlow(InterviewDraftState())
    val interviewDraft: StateFlow<InterviewDraftState> = _interviewDraft.asStateFlow()

    private val _showPersonEditor = MutableStateFlow(false)
    val showPersonEditor: StateFlow<Boolean> = _showPersonEditor.asStateFlow()
    val editingPerson = MutableStateFlow<Person?>(null)

    private val _showRelationshipEditor = MutableStateFlow(false)
    val showRelationshipEditor: StateFlow<Boolean> = _showRelationshipEditor.asStateFlow()
    val editingRelationship = MutableStateFlow<EmotionalRelationship?>(null)

    private val _showEcoMapEditor = MutableStateFlow(false)
    val showEcoMapEditor: StateFlow<Boolean> = _showEcoMapEditor.asStateFlow()
    val editingEcoMapNode = MutableStateFlow<EcoMapNode?>(null)

    private val _showLegend = MutableStateFlow(false)
    val showLegend: StateFlow<Boolean> = _showLegend.asStateFlow()

    private val _showReport = MutableStateFlow(false)
    val showReport: StateFlow<Boolean> = _showReport.asStateFlow()

    private val _showCaseList = MutableStateFlow(false)
    val showCaseList: StateFlow<Boolean> = _showCaseList.asStateFlow()

    // Canvas display toggles
    private val _showEmotionalBonds = MutableStateFlow(true)
    val showEmotionalBonds: StateFlow<Boolean> = _showEmotionalBonds.asStateFlow()

    private val _showClinicalBadges = MutableStateFlow(true)
    val showClinicalBadges: StateFlow<Boolean> = _showClinicalBadges.asStateFlow()

    private val _lastSavedLabel = MutableStateFlow("Saved on device")
    val lastSavedLabel: StateFlow<String> = _lastSavedLabel.asStateFlow()

    private var pendingAutoSaveJob: Job? = null
    private var hasHydratedStorage = false

    init {
        if (storageFile != null) {
            val restored = LocalSessionStorage.loadSnapshot(storageFile)
            if (restored != null) {
                if (restored.cases.isNotEmpty()) {
                    repository.restoreState(restored.cases, restored.activeCaseId)
                }
                _interviewDraft.value = restored.interviewDraft
                _lastSavedLabel.value = "Restored from device"
            }
        }
        hasHydratedStorage = true

        viewModelScope.launch {
            combine(repository.cases, repository.activeCaseId) { casesList, activeId ->
                casesList.find { it.id == activeId } ?: casesList.firstOrNull()
            }.collect { active ->
                if (active != null) {
                    _currentCase.value = active
                    recalculateLayout(active)
                    _insights.value = GenogramAnalyzer.analyzeCase(active)
                }
                scheduleAutoSave()
            }
        }
    }

    private fun scheduleAutoSave() {
        val targetFile = storageFile ?: return
        if (!hasHydratedStorage) return
        pendingAutoSaveJob?.cancel()
        pendingAutoSaveJob = viewModelScope.launch {
            delay(250L)
            val snapshot = PersistedWorkspaceSnapshot(
                cases = repository.cases.value,
                activeCaseId = repository.activeCaseId.value,
                interviewDraft = _interviewDraft.value,
                savedAtMs = System.currentTimeMillis()
            )
            val ok = withContext(Dispatchers.IO) {
                LocalSessionStorage.saveSnapshot(targetFile, snapshot)
            }
            if (ok) {
                _lastSavedLabel.value = "Saved on device"
            }
        }
    }

    private fun recalculateLayout(genCase: GenogramCase, forceAuto: Boolean = false) {
        _layoutResult.value = AutoLayoutEngine.calculateLayout(genCase, forceAuto)
    }

    fun selectPerson(personId: String?) {
        _selectedPersonId.value = personId
        _selectedRelationshipId.value = null
    }

    fun selectRelationship(relationshipId: String?) {
        _selectedRelationshipId.value = relationshipId
        _selectedPersonId.value = null
    }

    fun switchCase(caseId: String) {
        repository.setActiveCase(caseId)
        _selectedPersonId.value = null
        _selectedRelationshipId.value = null
        _showCaseList.value = false
    }

    fun createNewCase(title: String, clientCode: String, notes: String) {
        val newCase = repository.createNewCase(title, clientCode, notes)
        _showCaseList.value = false
        // Automatically start the guided questionnaire for the newly created case!
        openWalkthrough()
    }

    fun deleteCurrentCase() {
        val currentId = _currentCase.value.id
        repository.deleteCase(currentId)
        _selectedPersonId.value = null
    }

    fun openWalkthrough() {
        _showWalkthrough.value = true
        _selectedPersonId.value = null
    }

    fun startNewWalkthrough() {
        _interviewDraft.value = InterviewDraftState()
        _showWalkthrough.value = true
        _selectedPersonId.value = null
        scheduleAutoSave()
    }

    fun updateInterviewDraft(updated: InterviewDraftState) {
        _interviewDraft.value = updated
        scheduleAutoSave()
    }

    fun applyClientSpellingToClientName(spelledText: String) {
        val cleaned = spelledText.trim().take(120)
        if (cleaned.isEmpty()) return
        val currentDraft = _interviewDraft.value
        _interviewDraft.value = currentDraft.copy(
            bps = currentDraft.bps.copy(clientName = cleaned)
        )
        scheduleAutoSave()
    }

    fun openMapFromInterview(tab: WorkspaceTab, draftSnapshot: GenogramCase?) {
        if (draftSnapshot != null) {
            repository.saveCase(draftSnapshot)
            repository.setActiveCase(draftSnapshot.id)
        }
        _activeWorkspaceTab.value = tab
        _showWalkthrough.value = false
    }

    fun closeWalkthrough() {
        _showWalkthrough.value = false
    }

    fun openPersonEditor(person: Person? = null) {
        editingPerson.value = person
        _showPersonEditor.value = true
    }

    fun closePersonEditor() {
        _showPersonEditor.value = false
        editingPerson.value = null
    }

    fun savePerson(person: Person) {
        repository.addOrUpdatePerson(_currentCase.value.id, person)
        closePersonEditor()
    }

    fun deletePerson(personId: String) {
        repository.deletePerson(_currentCase.value.id, personId)
        if (_selectedPersonId.value == personId) {
            _selectedPersonId.value = null
        }
    }

    val prefillPerson1Id = MutableStateFlow<String?>(null)

    fun openRelationshipEditor(rel: EmotionalRelationship? = null, prefillPerson1: String? = null, prefillPerson2: String? = null) {
        prefillPerson1Id.value = prefillPerson1
        val relToEdit = rel ?: if (prefillPerson1 != null && prefillPerson2 != null) {
            EmotionalRelationship(
                caseId = _currentCase.value.id,
                person1Id = prefillPerson1,
                person2Id = prefillPerson2
            )
        } else null
        editingRelationship.value = relToEdit
        _showRelationshipEditor.value = true
    }

    fun closeRelationshipEditor() {
        _showRelationshipEditor.value = false
        editingRelationship.value = null
        prefillPerson1Id.value = null
    }

    fun saveRelationship(relationship: EmotionalRelationship) {
        repository.addOrUpdateEmotionalRelationship(_currentCase.value.id, relationship)
        closeRelationshipEditor()
    }

    fun deleteRelationship(relationshipId: String) {
        repository.deleteEmotionalRelationship(_currentCase.value.id, relationshipId)
        if (_selectedRelationshipId.value == relationshipId) {
            _selectedRelationshipId.value = null
        }
    }

    fun saveUnion(union: FamilyUnion) {
        repository.addOrUpdateUnion(_currentCase.value.id, union)
    }

    fun deleteUnion(unionId: String) {
        repository.deleteUnion(_currentCase.value.id, unionId)
    }

    fun updateNodeDragPosition(personId: String, newX: Float, newY: Float) {
        // Immediate local coordinate update for responsive drag feedback
        val current = _layoutResult.value
        val existingNode = current.nodes[personId]
        if (existingNode != null) {
            val updatedNodes = current.nodes.toMutableMap().apply {
                put(
                    personId,
                    existingNode.copy(
                        position = androidx.compose.ui.geometry.Offset(newX, newY),
                        bounds = androidx.compose.ui.geometry.Rect(
                            newX - AutoLayoutEngine.SYMBOL_SIZE / 2f,
                            newY - AutoLayoutEngine.SYMBOL_SIZE / 2f,
                            newX + AutoLayoutEngine.SYMBOL_SIZE / 2f,
                            newY + AutoLayoutEngine.SYMBOL_SIZE / 2f
                        )
                    )
                )
            }
            _layoutResult.value = current.copy(nodes = updatedNodes)
        }
    }

    fun commitNodeDragPosition(personId: String, x: Float, y: Float) {
        repository.updatePersonPosition(_currentCase.value.id, personId, x, y)
    }

    fun resetToAutoLayout() {
        repository.resetAutoLayout(_currentCase.value.id)
    }

    fun toggleEmotionalBonds() {
        _showEmotionalBonds.value = !_showEmotionalBonds.value
    }

    fun toggleClinicalBadges() {
        _showClinicalBadges.value = !_showClinicalBadges.value
    }

    fun toggleLegend() {
        _showLegend.value = !_showLegend.value
    }

    fun toggleReport() {
        _showReport.value = !_showReport.value
    }

    fun toggleCaseList() {
        _showCaseList.value = !_showCaseList.value
    }

    fun setWorkspaceTab(tab: WorkspaceTab) {
        _activeWorkspaceTab.value = tab
    }

    fun openEcoMapEditor(node: EcoMapNode? = null) {
        editingEcoMapNode.value = node
        _showEcoMapEditor.value = true
    }

    fun closeEcoMapEditor() {
        _showEcoMapEditor.value = false
        editingEcoMapNode.value = null
    }

    fun saveEcoMapNode(node: EcoMapNode) {
        repository.addOrUpdateEcoMapNode(_currentCase.value.id, node)
        closeEcoMapEditor()
    }

    fun deleteEcoMapNode(nodeId: String) {
        repository.deleteEcoMapNode(_currentCase.value.id, nodeId)
        closeEcoMapEditor()
    }

    fun getExportText(): String {
        return repository.exportCaseAsText(_currentCase.value)
    }
}

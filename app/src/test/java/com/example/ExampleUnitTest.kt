package com.example

import com.example.analysis.GenogramAnalyzer
import com.example.data.GenogramRepository
import com.example.data.LocalSessionStorage
import com.example.data.PersistedWorkspaceSnapshot
import com.example.export.ClinicalPrintExporter
import com.example.layout.AutoLayoutEngine
import com.example.model.BiopsychosocialAssessment
import com.example.model.BiopsychosocialHelper
import com.example.model.BiopsychosocialPromptKeys
import com.example.model.FollowUpDetail
import com.example.model.Gender
import com.example.model.PromptStatus
import com.example.sync.ClientSpellingSubmission
import com.example.sync.ClientViewMode
import com.example.sync.InMemoryLiveSessionTransport
import com.example.sync.LiveSessionViewModel
import com.example.sync.LiveUiState
import com.example.sync.NearbyWireCodec
import com.example.sync.NearbyWireMessage
import com.example.sync.PairingQrPayload
import com.example.sync.SessionSyncHelper
import androidx.compose.ui.unit.dp
import com.example.sync.UnlockedRegionRect
import com.example.ui.adaptive.WindowWidthTier
import com.example.ui.questionnaire.ExtendedRelativeRole
import com.example.ui.questionnaire.InterviewCatalog
import com.example.ui.questionnaire.InterviewDraftState
import com.example.ui.questionnaire.QuestionnaireChildItem
import com.example.ui.questionnaire.QuestionnaireExtendedRelativeItem
import com.example.ui.questionnaire.QuestionnaireStepParentItem
import com.example.ui.questionnaire.compileGuidedCase
import com.example.ui.sync.PureQrCodeEncoder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun autoLayoutEngine_computesPositionsForAllMembers() {
        val repo = GenogramRepository()
        val seedCase = repo.getActiveCase()
        assertNotNull("Seed case must exist", seedCase)

        val layoutResult = AutoLayoutEngine.calculateLayout(seedCase!!)
        assertEquals("Layout nodes count must match members", seedCase.members.size, layoutResult.nodes.size)
        assertTrue("Content bounds must have positive area", layoutResult.contentBounds.width > 0)
        assertTrue("Content bounds height must be positive", layoutResult.contentBounds.height > 0)
    }

    @Test
    fun autoLayoutEngine_spreadsNodesWithoutOverlapsAndClearsUnionBars() {
        val repo = GenogramRepository()
        val seedCase = repo.getActiveCase()!!
        val layout = AutoLayoutEngine.calculateLayout(seedCase, forceAuto = true)

        val allNodes = layout.nodes.values.toList()
        for (i in allNodes.indices) {
            for (j in i + 1 until allNodes.size) {
                val a = allNodes[i]
                val b = allNodes[j]
                val dx = kotlin.math.abs(a.position.x - b.position.x)
                val dy = kotlin.math.abs(a.position.y - b.position.y)
                if (dy < 10f) {
                    assertTrue(
                        "Same-generation nodes ${a.person.firstName} and ${b.person.firstName} must be well spaced (dx=$dx)",
                        dx >= AutoLayoutEngine.PARTNER_SPACING - 1f
                    )
                } else {
                    assertTrue(
                        "Different-generation nodes must have ample vertical separation (dy=$dy)",
                        dy >= AutoLayoutEngine.GENERATION_SPACING - 1f
                    )
                }
            }
        }

        for (union in layout.unions) {
            val partnerY = maxOf(union.partner1Pos.y, union.partner2Pos.y)
            assertTrue(
                "Union bar must sit cleanly below partner name/tag labels",
                union.unionBarCenter.y >= partnerY + AutoLayoutEngine.SYMBOL_SIZE / 2f + 50f
            )
        }
    }

    @Test
    fun genogramAnalyzer_detectsTriangulationAndSubstancePattern() {
        val repo = GenogramRepository()
        val seedCase = repo.getActiveCase()
        assertNotNull(seedCase)

        val insights = GenogramAnalyzer.analyzeCase(seedCase!!)
        assertTrue("Must detect systemic insights", insights.isNotEmpty())

        val triangulation = insights.find { it.category == "Systemic Triangulation" }
        assertNotNull("Must detect Bowenian Triangulation", triangulation)

        val substancePattern = insights.find { it.category == "Intergenerational Pattern" }
        assertNotNull("Must detect intergenerational pattern", substancePattern)
    }

    @Test
    fun biopsychosocialAssessment_startsCompletelyBlankWithNoExamples() {
        val fresh = BiopsychosocialAssessment()
        assertFalse("Fresh assessment must start unpopulated", fresh.isPopulated())
        assertEquals("", fresh.clientName)
        assertEquals("", fresh.workerName)
        assertEquals("", fresh.presentingProblem)
        assertEquals("", fresh.mentalHealthHistoryDetails)
        assertTrue(fresh.followUpNotes.isEmpty())
        assertTrue(fresh.revisitPromptKeys.isEmpty())
        assertNull(fresh.gender)
        assertNull(fresh.parsedBirthYear())
    }

    @Test
    fun biopsychosocialAssessment_tracksStatusRevisitAndFollowUpDetails() {
        var bps = BiopsychosocialAssessment()
        assertEquals(
            PromptStatus.UNANSWERED,
            bps.statusFor(BiopsychosocialPromptKeys.PRESENTING_PROBLEM, bps.presentingProblem)
        )

        bps = bps.copy(presentingProblem = "N/A")
        assertEquals(
            PromptStatus.NA,
            bps.statusFor(BiopsychosocialPromptKeys.PRESENTING_PROBLEM, bps.presentingProblem)
        )

        bps = bps.toggleRevisit(BiopsychosocialPromptKeys.PRESENTING_PROBLEM)
        assertEquals(
            PromptStatus.REVISIT,
            bps.statusFor(BiopsychosocialPromptKeys.PRESENTING_PROBLEM, bps.presentingProblem)
        )

        bps = bps.toggleRevisit(BiopsychosocialPromptKeys.PRESENTING_PROBLEM)
            .copy(mentalHealthHistoryDetails = "Brief counseling in 2021")
            .updateFollowUp(
                BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY,
                FollowUpDetail(onset = "2021", duration = "6 months", frequency = "Weekly", context = "Career transition")
            )
        assertEquals(
            PromptStatus.ANSWERED,
            bps.statusFor(BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY, bps.mentalHealthHistoryDetails)
        )
        assertTrue(bps.followUpFor(BiopsychosocialPromptKeys.MENTAL_HEALTH_HISTORY).hasContent())
    }

    @Test
    fun interviewCatalog_coversAllTwentyOneStepsAndComputesStepStatus() {
        assertEquals(21, InterviewCatalog.steps.size)
        assertEquals("Strengths & Protective Factors", InterviewCatalog.steps[16].domain)
        assertEquals("Clinical Impressions", InterviewCatalog.steps[17].domain)
        val blankBps = BiopsychosocialAssessment()
        assertEquals(
            PromptStatus.UNANSWERED,
            InterviewCatalog.stepStatus(InterviewCatalog.steps[1], blankBps, ecoMapCount = 0, familyCount = 0)
        )

        val flaggedBps = blankBps.toggleRevisit(BiopsychosocialPromptKeys.BIO_PHYSICAL_HEALTH)
        assertEquals(
            PromptStatus.REVISIT,
            InterviewCatalog.stepStatus(InterviewCatalog.steps[4], flaggedBps, ecoMapCount = 0, familyCount = 0)
        )
    }

    @Test
    fun biopsychosocialHelper_parsesBirthYearAndDerivesEcoMapDeterministically() {
        val assessment = BiopsychosocialAssessment(
            clientName = "Alex Morgan",
            birthDate = "04/15/1988",
            gender = Gender.NON_BINARY,
            socialNetworkCommunity = "Weekly community choir and close friends",
            faithCommunityParticipation = "N/A",
            employmentStatusSchedule = "Full-time clinic nurse"
        )
        assertEquals(1988, assessment.parsedBirthYear())

        val derivedNodes = BiopsychosocialHelper.deriveDefaultEcoMapNodes(assessment)
        assertEquals(2, derivedNodes.size)
        assertTrue(derivedNodes.any { it.label.contains("Social") })
        assertTrue(derivedNodes.any { it.label.contains("Workplace") })
    }

    @Test
    fun genogramRepository_upsertsGuidedCaseAndExportsFullAssessmentWithFollowUps() {
        val repo = GenogramRepository()
        val bps = BiopsychosocialAssessment(
            clientName = "Jordan Lee",
            workerName = "Dr. Patel",
            presentingProblem = "Work stress",
            mentalHealthHistoryDetails = "Prior short-term support in college",
            impressions = "Strong social resilience"
        ).updateFollowUp(
            BiopsychosocialPromptKeys.PRESENTING_PROBLEM,
            FollowUpDetail(onset = "3 months ago", frequency = "Daily")
        ).toggleRevisit(BiopsychosocialPromptKeys.IMPRESSIONS)

        val draft = InterviewDraftState(bps = bps)
        val compiledCase = compileGuidedCase(draft)
        repo.saveCase(compiledCase)
        repo.setActiveCase(compiledCase.id)

        val active = repo.getActiveCase()
        assertEquals(compiledCase.id, active?.id)

        val report = repo.exportCaseAsText(active!!)
        assertTrue(report.contains("BIOPSYCHOSOCIAL ASSESSMENT"))
        assertTrue(report.contains("Jordan Lee"))
        assertTrue(report.contains("Prior short-term support in college"))
        assertTrue(report.contains("Onset: 3 months ago"))
        assertTrue(report.contains("[Revisit later]"))
        assertTrue(report.contains("Strong social resilience"))
        assertTrue(report.contains("ECO-MAP EXTERNAL SYSTEMS"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun dualDeviceSimulation_hostStartsClientJoinsFilteredSyncAndPointerRoundtrip() {
        val testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            runTest(testDispatcher) {
            val sharedTransport = InMemoryLiveSessionTransport(
                hostUid = "practitioner_laptop_uid",
                viewerUid = "client_tablet_uid"
            )
            val hostVm = LiveSessionViewModel(sharedTransport, currentUserId = "practitioner_laptop_uid")
            val clientTabletVm = LiveSessionViewModel(sharedTransport, currentUserId = "client_tablet_uid")

            val repo = GenogramRepository()
            val baseCase = repo.getActiveCase()!!
            val privateImpressions = "CONFIDENTIAL CLINICAL FORMULATION: Suspect guarded attachment."
            val privateTherapistNote = "PRIVATE THERAPIST NOTE: Follow up on boundary work."
            val clinicalCase = baseCase.copy(
                therapistNotes = privateTherapistNote,
                biopsychosocial = baseCase.biopsychosocial.copy(
                    clientName = "Jordan Lee",
                    impressions = privateImpressions
                )
            )

            // 1. Practitioner Host starts live session with 4-digit lock passcode
            hostVm.startHostSession(
                lockPasscode = "4829",
                activeViewMode = ClientViewMode.GUIDED_STEP,
                stepIndex = 4,
                activeCase = clinicalCase
            )
            advanceUntilIdle()

            assertTrue("Host session should be live", hostVm.hostState.value.isLive)
            val sessionCode = hostVm.hostState.value.sessionCode
            assertTrue("Generated code must be 6 valid characters", SessionSyncHelper.isValidSessionCode(sessionCode))
            assertFalse("Client not connected yet", hostVm.hostState.value.clientConnected)

            // Verify QR pairing URI (session ID + passcode hash) and ZXing QR matrix generation
            val qrUri = hostVm.hostState.value.qrPairingUri
            val parsedQr = PairingQrPayload.parse(qrUri)
            assertNotNull("Pairing QR URI must parse cleanly", parsedQr)
            assertEquals(sessionCode, parsedQr!!.sessionCode)
            assertEquals(64, parsedQr.passcodeHash.length)

            val qrMatrix = PureQrCodeEncoder.encode(qrUri)
            assertTrue("ZXing QR code must be at least 25x25 modules", qrMatrix.size >= 25)
            assertTrue("Top-left finder pattern corner must be dark", qrMatrix[0][0])

            // 2. Client Tablet scans QR code -> immediately locks into read-only Client Viewer
            clientTabletVm.joinFromScannedQr(qrUri)
            advanceUntilIdle()

            assertTrue("Client tablet must lock immediately on join", clientTabletVm.isClientLocked.value)
            assertTrue("Host must detect connected client tablet", hostVm.hostState.value.clientConnected)

            val initialClientView = (clientTabletVm.clientViewState.value as? LiveUiState.Active)?.data
            assertNotNull("Client tablet must receive live view snapshot", initialClientView)
            assertEquals("Biological Determinants", initialClientView!!.domainTitle)
            assertEquals(5, initialClientView.stepNumber)

            // 3. Host navigates to Step 17 (Impressions) -> private impressions & therapist notes NEVER leak
            hostVm.syncHostStateIfLive(
                activeViewMode = ClientViewMode.GUIDED_STEP,
                stepIndex = 17,
                activeCase = clinicalCase
            )
            advanceUntilIdle()

            val reflectionView = (clientTabletVm.clientViewState.value as LiveUiState.Active).data
            assertEquals("Reflection", reflectionView.domainTitle)
            assertFalse(
                "Private clinical impressions must never appear in client prompt",
                reflectionView.promptText.contains(privateImpressions) ||
                    reflectionView.secondaryPromptText.contains(privateImpressions)
            )
            assertFalse(
                "Private therapist notes must never appear in client snapshot",
                reflectionView.toString().contains(privateTherapistNote) ||
                    reflectionView.toString().contains("CONFIDENTIAL")
            )

            // 4. Host switches to Genogram view & verifies filtered nodes/relationships arrive on tablet
            hostVm.syncHostStateIfLive(
                activeViewMode = ClientViewMode.GENOGRAM,
                stepIndex = 18,
                activeCase = clinicalCase
            )
            advanceUntilIdle()

            val genogramView = (clientTabletVm.clientViewState.value as LiveUiState.Active).data
            assertEquals(ClientViewMode.GENOGRAM, genogramView.activeViewMode)
            assertEquals(clinicalCase.members.size, genogramView.genogramNodes.size)
            assertEquals(clinicalCase.emotionalRelationships.size, genogramView.genogramRelationships.size)

            // 5. Host toggles Pause Client Screen on & off
            hostVm.toggleHostPause()
            advanceUntilIdle()
            assertTrue(
                "Client tablet must enter paused state immediately",
                (clientTabletVm.clientViewState.value as LiveUiState.Active).data.paused
            )
            hostVm.toggleHostPause()
            advanceUntilIdle()
            assertFalse(
                "Client tablet must resume when host unpauses",
                (clientTabletVm.clientViewState.value as LiveUiState.Active).data.paused
            )

            // 6. Client Tablet taps & drags on the Genogram -> Host receives exact normalized Client Pointer
            clientTabletVm.sendClientPointer(
                sessionCode = sessionCode,
                x = 0.36f,
                y = 0.74f,
                active = true,
                viewMode = ClientViewMode.GENOGRAM,
                forceSend = true
            )
            advanceUntilIdle()

            val hostPointer = hostVm.clientPointer.value
            assertNotNull("Host must receive client touch pointer in real time", hostPointer)
            assertEquals(0.36f, hostPointer!!.x, 0.001f)
            assertEquals(0.74f, hostPointer.y, 0.001f)
            assertTrue("Pointer must be active while touching", hostPointer.active)
            assertEquals(ClientViewMode.GENOGRAM, hostPointer.viewMode)

            // Client releases touch -> Host receives release state for smooth fade-out
            clientTabletVm.sendClientPointer(
                sessionCode = sessionCode,
                x = 0.36f,
                y = 0.74f,
                active = false,
                viewMode = ClientViewMode.GENOGRAM,
                forceSend = true
            )
            advanceUntilIdle()
            assertFalse("Pointer should mark inactive on release", hostVm.clientPointer.value!!.active)

            // 7. Passcode-protected exit on Client Tablet
            assertFalse("Wrong 4-digit PIN must not unlock tablet", clientTabletVm.attemptUnlockClientViewer("1111"))
            assertTrue("Tablet must remain locked after wrong PIN", clientTabletVm.isClientLocked.value)

            assertTrue("Correct 4-digit PIN must unlock tablet", clientTabletVm.attemptUnlockClientViewer("4829"))
            assertFalse("Tablet must unlock and exit after valid PIN", clientTabletVm.isClientLocked.value)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun dualDeviceSimulation_endedSessionAllowsSafeClientExit() {
        val testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            runTest(testDispatcher) {
                val sharedTransport = InMemoryLiveSessionTransport()
                val hostVm = LiveSessionViewModel(sharedTransport, currentUserId = "host_uid")
                val clientVm = LiveSessionViewModel(sharedTransport, currentUserId = "viewer_uid")
                val seedCase = GenogramRepository().getActiveCase()!!

                hostVm.startHostSession("9012", ClientViewMode.ECO_MAP, 17, seedCase)
                advanceUntilIdle()
                val code = hostVm.hostState.value.sessionCode

                clientVm.joinAsClientViewer(code)
                advanceUntilIdle()
                assertTrue(clientVm.isClientLocked.value)

                hostVm.endHostSession()
                advanceUntilIdle()

                val endedView = (clientVm.clientViewState.value as LiveUiState.Active).data
                assertEquals("ENDED", endedView.status)
                assertTrue("Ended session allows safe exit", clientVm.attemptUnlockClientViewer("0000"))
                assertFalse(clientVm.isClientLocked.value)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun nearbyWireCodec_roundTripsFilteredClientViewAndPointerBytes() {
        val seedCase = GenogramRepository().getActiveCase()!!
        val privateCase = seedCase.copy(
            therapistNotes = "SECRET NOTE",
            biopsychosocial = seedCase.biopsychosocial.copy(impressions = "PRIVATE IMPRESSION")
        )
        val code = "K7M4P2"
        val hash = SessionSyncHelper.hashPasscode(code, "3579")
        val filtered = SessionSyncHelper.buildFilteredClientView(
            sessionCode = code,
            hostUid = "host_1",
            viewerUid = "tablet_1",
            passcodeHash = hash,
            activeViewMode = ClientViewMode.GENOGRAM,
            paused = true,
            stepIndex = 16,
            activeCase = privateCase
        )

        val bytes = NearbyWireCodec.encodeClientViewPacket(filtered)
        val rawJson = String(bytes, Charsets.UTF_8)
        assertFalse("Private impressions must never be serialized to Nearby bytes", rawJson.contains("PRIVATE IMPRESSION"))
        assertFalse("Private therapist notes must never be serialized to Nearby bytes", rawJson.contains("SECRET NOTE"))

        val decoded = NearbyWireCodec.decodePacket(bytes) as? NearbyWireMessage.ClientViewUpdate
        assertNotNull("Decoded Nearby packet must be ClientViewUpdate", decoded)
        assertEquals(code, decoded!!.view.sessionCode)
        assertEquals(hash, decoded.view.passcodeHash)
        assertTrue(decoded.view.paused)
        assertEquals(ClientViewMode.GENOGRAM, decoded.view.activeViewMode)
        assertEquals(seedCase.members.size, decoded.view.genogramNodes.size)

        val pointerBytes = NearbyWireCodec.encodePointerPacket(
            com.example.sync.ClientPointerState(
                x = 0.25f,
                y = 0.80f,
                active = true,
                viewMode = ClientViewMode.ECO_MAP,
                clientTimestampMs = 123456789L
            )
        )
        val decodedPointer = NearbyWireCodec.decodePacket(pointerBytes) as? NearbyWireMessage.PointerUpdate
        assertNotNull("Decoded Nearby pointer must be PointerUpdate", decodedPointer)
        assertEquals(0.25f, decodedPointer!!.pointer.x, 0.001f)
        assertEquals(0.80f, decodedPointer.pointer.y, 0.001f)
        assertTrue(decodedPointer.pointer.active)
        assertEquals(ClientViewMode.ECO_MAP, decodedPointer.pointer.viewMode)

        // Verify Client Name Spelling packet roundtrip over Nearby bytes
        val spellingBytes = NearbyWireCodec.encodeClientSpellingPacket(
            ClientSpellingSubmission(text = "Siobhan O'Connor", submittedAtMs = 987654321L)
        )
        val decodedSpelling = NearbyWireCodec.decodePacket(spellingBytes) as? NearbyWireMessage.ClientSpellingUpdate
        assertNotNull("Decoded Nearby spelling must be ClientSpellingUpdate", decodedSpelling)
        assertEquals("Siobhan O'Connor", decodedSpelling!!.submission.text)
        assertEquals(987654321L, decodedSpelling.submission.submittedAtMs)
    }

    @Test
    fun localSessionStorage_savesAndReloadsFullWorkspaceAndDraftAtomically() {
        val tempFile = File.createTempFile("therageno_autosave_test_", ".json")
        tempFile.delete()
        try {
            val repo = GenogramRepository()
            val draft = InterviewDraftState(
                currentStep = 16,
                bps = BiopsychosocialAssessment(
                    clientName = "Saoirse Quinn",
                    pronouns = "she/her",
                    workerName = "Dr. Alvarez",
                    presentingProblem = "Life transition stress",
                    strengthsAndProtectiveFactors = "Strong artistic creativity and close siblings",
                    gender = Gender.FEMALE
                ).updateFollowUp(
                    BiopsychosocialPromptKeys.PRESENTING_PROBLEM,
                    FollowUpDetail(onset = "2 months", duration = "Ongoing", frequency = "Weekly", context = "Relocation")
                ).toggleRevisit(BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE),
                hasStepParents = true,
                stepParentsList = listOf(
                    QuestionnaireStepParentItem(name = "Martin", gender = Gender.MALE, partnerOfParent = "MOTHER")
                ),
                hasExtendedFamily = true,
                extendedFamilyList = listOf(
                    QuestionnaireExtendedRelativeItem(name = "Nora", role = ExtendedRelativeRole.MATERNAL_GRANDMOTHER),
                    QuestionnaireExtendedRelativeItem(name = "Liam", role = ExtendedRelativeRole.MATERNAL_UNCLE)
                )
            )
            val compiled = compileGuidedCase(draft)
            repo.saveCase(compiled)
            repo.setActiveCase(compiled.id)

            val snapshot = PersistedWorkspaceSnapshot(
                cases = repo.cases.value,
                activeCaseId = compiled.id,
                interviewDraft = draft,
                savedAtMs = 1733760000000L
            )
            LocalSessionStorage.saveSnapshot(tempFile, snapshot)
            assertTrue("Autosave file must exist after atomic write", tempFile.exists())

            val loaded = LocalSessionStorage.loadSnapshot(tempFile)
            assertNotNull("Loaded snapshot must not be null", loaded)
            assertEquals(compiled.id, loaded!!.activeCaseId)
            assertEquals(16, loaded.interviewDraft.currentStep)
            assertEquals("Saoirse Quinn", loaded.interviewDraft.bps.clientName)
            assertEquals("she/her", loaded.interviewDraft.bps.pronouns)
            assertEquals(
                "Strong artistic creativity and close siblings",
                loaded.interviewDraft.bps.strengthsAndProtectiveFactors
            )
            assertTrue(loaded.interviewDraft.bps.revisitPromptKeys.contains(BiopsychosocialPromptKeys.STRENGTHS_PROTECTIVE))
            assertEquals("2 months", loaded.interviewDraft.bps.followUpFor(BiopsychosocialPromptKeys.PRESENTING_PROBLEM).onset)
            assertEquals(1, loaded.interviewDraft.stepParentsList.size)
            assertEquals("Martin", loaded.interviewDraft.stepParentsList.first().name)
            assertEquals(2, loaded.interviewDraft.extendedFamilyList.size)
            assertEquals(ExtendedRelativeRole.MATERNAL_UNCLE, loaded.interviewDraft.extendedFamilyList[1].role)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun extendedFamilyBuilder_compilesFourGenerationsAndLaysOutWithoutOverlap() {
        val draft = InterviewDraftState(
            bps = BiopsychosocialAssessment(
                clientName = "Maya Lin",
                pronouns = "she/they",
                gender = Gender.FEMALE
            ),
            hasPartner = true,
            partnerName = "Devon",
            partnerGender = Gender.NON_BINARY,
            hasChildren = true,
            childrenList = listOf(QuestionnaireChildItem(name = "Kai", age = "6", gender = Gender.MALE)),
            includeParents = true,
            motherName = "Mei",
            fatherName = "David",
            hasStepParents = true,
            stepParentsList = listOf(
                QuestionnaireStepParentItem(name = "Carlos", gender = Gender.MALE, partnerOfParent = "MOTHER")
            ),
            hasExtendedFamily = true,
            extendedFamilyList = listOf(
                QuestionnaireExtendedRelativeItem(name = "Popo", role = ExtendedRelativeRole.MATERNAL_GRANDMOTHER),
                QuestionnaireExtendedRelativeItem(name = "Gonggong", role = ExtendedRelativeRole.MATERNAL_GRANDFATHER),
                QuestionnaireExtendedRelativeItem(name = "Aunt Grace", role = ExtendedRelativeRole.MATERNAL_AUNT)
            )
        )

        val compiled = compileGuidedCase(draft)
        val generations = compiled.members.map { it.generation }.toSet()
        assertEquals("Should span 4 generations (0..3)", setOf(0, 1, 2, 3), generations)
        assertTrue(compiled.members.any { it.firstName == "Carlos" && it.generation == 1 })
        assertTrue(compiled.members.any { it.firstName == "Popo" && it.generation == 0 })
        assertTrue(compiled.members.any { it.firstName == "Aunt Grace" && it.generation == 1 })

        val layout = AutoLayoutEngine.calculateLayout(compiled, forceAuto = true)
        assertEquals(compiled.members.size, layout.nodes.size)
        val nodes = layout.nodes.values.toList()
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val a = nodes[i]
                val b = nodes[j]
                val dx = kotlin.math.abs(a.position.x - b.position.x)
                val dy = kotlin.math.abs(a.position.y - b.position.y)
                if (dy < 10f) {
                    assertTrue(
                        "Same-generation nodes ${a.person.firstName} and ${b.person.firstName} must not overlap (dx=$dx)",
                        dx >= AutoLayoutEngine.PARTNER_SPACING - 1f
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun clientSpellingHelper_togglesAndSyncsFromClientTabletToHost() {
        val testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            runTest(testDispatcher) {
                val sharedTransport = InMemoryLiveSessionTransport()
                val hostVm = LiveSessionViewModel(sharedTransport, currentUserId = "host_uid")
                val clientVm = LiveSessionViewModel(sharedTransport, currentUserId = "viewer_uid")
                val seedCase = GenogramRepository().getActiveCase()!!

                hostVm.startHostSession("1357", ClientViewMode.GUIDED_STEP, 0, seedCase)
                advanceUntilIdle()
                val code = hostVm.hostState.value.sessionCode

                clientVm.joinAsClientViewer(code)
                advanceUntilIdle()

                assertFalse("Client spelling helper must be off by default", hostVm.hostState.value.allowClientSpelling)

                // Practitioner toggles "Let Client Spell Name" on
                hostVm.toggleClientSpelling(true, "Type how to spell your first name")
                advanceUntilIdle()

                val clientView = (clientVm.clientViewState.value as LiveUiState.Active).data
                assertTrue("Client tablet must receive allowClientSpelling = true", clientView.allowClientSpelling)
                assertEquals("Type how to spell your first name", clientView.spellingPromptLabel)

                // Client submits exact spelling
                clientVm.sendClientSpelling(code, "Niamh Gallagher")
                advanceUntilIdle()

                val received = hostVm.incomingClientSpelling.value
                assertNotNull("Host must receive client's spelling submission", received)
                assertEquals("Niamh Gallagher", received!!.text)

                hostVm.dismissIncomingSpelling()
                assertNull("Host dismiss must clear banner", hostVm.incomingClientSpelling.value)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun clinicalPrintExporter_generatesEscapedHtmlWithPronounsStrengthsEcoMapAndGenogram() {
        val draft = InterviewDraftState(
            bps = BiopsychosocialAssessment(
                clientName = "Alex <O'Brien> & Co",
                pronouns = "they/them",
                workerName = "Jordan Rivera, LCSW",
                presentingProblem = "Sleep & work stress",
                strengthsAndProtectiveFactors = "Consistent running routine and supportive sister"
            ),
            includeParents = true,
            motherName = "Elena"
        )
        val compiled = compileGuidedCase(draft)
        val html = ClinicalPrintExporter.buildPrintableClinicalHtml(compiled)

        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue("Must escape HTML special characters safely", html.contains("Alex &lt;O&#39;Brien&gt; &amp; Co"))
        assertFalse("Raw unescaped tag must never appear", html.contains("<O'Brien>"))
        assertTrue(html.contains("they/them"))
        assertTrue(html.contains("Consistent running routine and supportive sister"))
        assertTrue(html.contains("Eco-Map External Systems"))
        assertTrue(html.contains("Elena"))
    }

    @Test
    fun unlockedRegionRect_normalizesCoordinatesAndEnforcesHitBounds() {
        // Inverted drag (bottom-right to top-left) must normalize cleanly
        val inverted = UnlockedRegionRect(
            active = true,
            left = 0.82f,
            top = 0.74f,
            right = 0.18f,
            bottom = 0.22f
        ).normalized()
        assertTrue("Valid inverted drag must remain active", inverted.active)
        assertEquals(0.18f, inverted.left, 0.001f)
        assertEquals(0.22f, inverted.top, 0.001f)
        assertEquals(0.82f, inverted.right, 0.001f)
        assertEquals(0.74f, inverted.bottom, 0.001f)

        // Inside vs outside hit bounds
        assertTrue("Center of box must be allowed", inverted.contains(0.50f, 0.50f))
        assertTrue("Border edge must be allowed", inverted.contains(0.18f, 0.22f))
        assertFalse("Touch left of box must be blocked", inverted.contains(0.10f, 0.50f))
        assertFalse("Touch below box must be blocked", inverted.contains(0.50f, 0.90f))

        // Tiny accidental tap (< 4% width or height) must collapse to inactive full-lock
        val tiny = UnlockedRegionRect(
            active = true,
            left = 0.40f,
            top = 0.40f,
            right = 0.42f,
            bottom = 0.41f
        ).normalized()
        assertFalse("Tiny box must be rejected", tiny.active)
        assertTrue("Inactive region does not restrict full screen", tiny.contains(0.05f, 0.95f))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun dualDeviceSimulation_hostDragBoxUnlockSyncsToClientAndNearbyWireCodec() {
        val testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            runTest(testDispatcher) {
                val sharedTransport = InMemoryLiveSessionTransport()
                val hostVm = LiveSessionViewModel(sharedTransport, currentUserId = "host_uid")
                val clientVm = LiveSessionViewModel(sharedTransport, currentUserId = "viewer_uid")
                val seedCase = GenogramRepository().getActiveCase()!!

                // 1. 1-tap Simulate Dual Screen immediately starts session & activates simulated preview
                hostVm.startSimulatedDualScreenSession(
                    activeViewMode = ClientViewMode.GENOGRAM,
                    stepIndex = 19,
                    activeCase = seedCase
                )
                advanceUntilIdle()

                assertTrue("Host must be live after 1-tap simulation", hostVm.hostState.value.isLive)
                assertTrue("Simulated preview must be visible", hostVm.hostState.value.showSimulatedSecondScreen)
                assertTrue("Client connected badge must reflect active simulation", hostVm.hostState.value.clientConnected)
                val code = hostVm.hostState.value.sessionCode

                // 2. Join with second Client Tablet VM & verify custom spelling label + drag-box region sync
                clientVm.joinAsClientViewer(code)
                advanceUntilIdle()

                hostVm.toggleClientSpelling(true, "Spell relative's name")
                hostVm.setDrawingUnlockBox(true)
                assertTrue("Host must enter drawing mode", hostVm.hostState.value.isDrawingUnlockBox)

                val draggedBox = UnlockedRegionRect(
                    active = true,
                    left = 0.65f,
                    top = 0.70f,
                    right = 0.20f,
                    bottom = 0.25f
                )
                hostVm.setUnlockedRegion(draggedBox)
                advanceUntilIdle()

                assertFalse("Drawing mode must close after committing box", hostVm.hostState.value.isDrawingUnlockBox)
                val syncedToClient = (clientVm.clientViewState.value as LiveUiState.Active).data
                assertTrue("Client must receive active unlocked region", syncedToClient.unlockedRegion.active)
                assertEquals(0.20f, syncedToClient.unlockedRegion.left, 0.001f)
                assertEquals(0.25f, syncedToClient.unlockedRegion.top, 0.001f)
                assertEquals(0.65f, syncedToClient.unlockedRegion.right, 0.001f)
                assertEquals(0.70f, syncedToClient.unlockedRegion.bottom, 0.001f)

                // 3. Subsequent step/view sync must preserve both unlockedRegion and custom spellingPromptLabel
                hostVm.syncHostStateIfLive(
                    activeViewMode = ClientViewMode.ECO_MAP,
                    stepIndex = 18,
                    activeCase = seedCase
                )
                advanceUntilIdle()

                val afterNav = (clientVm.clientViewState.value as LiveUiState.Active).data
                assertEquals(ClientViewMode.ECO_MAP, afterNav.activeViewMode)
                assertTrue("Unlocked region must persist across navigation", afterNav.unlockedRegion.active)
                assertEquals(0.20f, afterNav.unlockedRegion.left, 0.001f)
                assertEquals("Spell relative's name", afterNav.spellingPromptLabel)

                // 4. NearbyWireCodec must serialize & deserialize unlockedRegion cleanly
                val wireBytes = NearbyWireCodec.encodeClientViewPacket(afterNav)
                val decoded = NearbyWireCodec.decodePacket(wireBytes) as? NearbyWireMessage.ClientViewUpdate
                assertNotNull("Decoded Nearby packet must exist", decoded)
                assertTrue(decoded!!.view.unlockedRegion.active)
                assertEquals(0.20f, decoded.view.unlockedRegion.left, 0.001f)
                assertEquals(0.70f, decoded.view.unlockedRegion.bottom, 0.001f)

                // 5. Clearing region re-locks full screen cleanly
                hostVm.clearUnlockedRegion()
                advanceUntilIdle()
                val clearedClient = (clientVm.clientViewState.value as LiveUiState.Active).data
                assertFalse("Client region must deactivate when host clears box", clearedClient.unlockedRegion.active)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun windowWidthTier_classifiesPhoneTabletAndChromebookBreakpoints() {
        val phone = WindowWidthTier.fromWidth(360.dp)
        assertEquals(WindowWidthTier.COMPACT, phone)
        assertFalse("Phone width should use bottom NavigationBar", phone.useNavigationRail)
        assertFalse("Phone width should not dock side-by-side pane", phone.supportsSideBySidePane)

        val narrowBoundary = WindowWidthTier.fromWidth(599.dp)
        assertEquals(WindowWidthTier.COMPACT, narrowBoundary)

        val tabletPortrait = WindowWidthTier.fromWidth(600.dp)
        assertEquals(WindowWidthTier.MEDIUM, tabletPortrait)
        assertTrue("Medium width should switch to NavigationRail", tabletPortrait.useNavigationRail)
        assertFalse("Medium width should keep floating client preview", tabletPortrait.supportsSideBySidePane)

        val chromebookDesktop = WindowWidthTier.fromWidth(1120.dp)
        assertEquals(WindowWidthTier.EXPANDED, chromebookDesktop)
        assertTrue("Chromebook width should use NavigationRail", chromebookDesktop.useNavigationRail)
        assertTrue("Chromebook width should dock side-by-side preview and outline sidebar", chromebookDesktop.supportsSideBySidePane)
    }
}

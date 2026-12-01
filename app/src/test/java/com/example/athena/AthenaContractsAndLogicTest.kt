package com.example.athena

import com.example.athena.data.models.*
import com.example.athena.util.PracticeQuestionSelector
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.*
import org.junit.Test

class AthenaContractsAndLogicTest {

    private val gson = Gson()

    @Test
    fun `QbResponse deserializes real Question Bank success envelope and subjects`() {
        val rawJson = """
            {
              "success": true,
              "data": [
                { "id": 1, "name": "Lectura Crítica", "code": "LC", "published_count": 49 },
                { "id": 2, "name": "Matemáticas", "code": "MAT", "published_count": 0 }
              ]
            }
        """.trimIndent()

        val type = object : TypeToken<QbResponse<List<SubjectDto>>>() {}.type
        val parsed: QbResponse<List<SubjectDto>> = gson.fromJson(rawJson, type)

        assertTrue(parsed.isOk)
        assertEquals(2, parsed.data?.size)
        assertEquals(1, parsed.data?.get(0)?.id)
        assertEquals("Lectura Crítica", parsed.data?.get(0)?.name)
        assertEquals(49, parsed.data?.get(0)?.resolvePublishedCount())
        assertEquals(0, parsed.data?.get(1)?.resolvePublishedCount())
    }

    @Test
    fun `ExamResultsData deserializes UUIDs, user_selected_option String and subject_performance percent`() {
        val rawJson = """
            {
              "success": true,
              "data": {
                "attempt": {
                  "id": "8e1f0d92-5c4a-4b1e-9a8d-123456789abc",
                  "title": "Simulacro Parcial — Lectura Crítica Saber 11",
                  "questions_count": 2,
                  "score": 10,
                  "correct_answers": 1,
                  "incorrect_answers": 0,
                  "omitted_answers": 1,
                  "accuracy": 50.0,
                  "total_time_seconds": 125,
                  "subject_performance": [
                    {
                      "subject_name": "Lectura Crítica",
                      "name": "Lectura Crítica",
                      "correct": 1,
                      "total": 2,
                      "percent": 50
                    }
                  ]
                },
                "questions_detail": [
                  {
                    "order": 1,
                    "question_id": "a1111111-2222-3333-4444-555555555555",
                    "statement": "¿Cuál es la intención principal de la caricatura?",
                    "subject_name": "Lectura Crítica",
                    "confirmed_media_assets": [
                      { "id": "m-1", "storage_path": "icfes/quino_01.png" }
                    ],
                    "options": [
                      { "id": "opt-a", "option_letter": "A", "option_text": "Criticar la rutina", "is_correct": true },
                      { "id": "opt-b", "option_letter": "B", "option_text": "Describir el paisaje", "is_correct": false }
                    ],
                    "user_selected_option": "A",
                    "user_selected_id": "opt-a",
                    "correct_option_letter": "A",
                    "correct_option_id": "opt-a",
                    "is_correct": true,
                    "is_omitted": false,
                    "explanation": "La viñeta contrasta el discurso con la acción repetitiva."
                  },
                  {
                    "order": 2,
                    "question_id": "b1111111-2222-3333-4444-555555555555",
                    "statement": "Segunda pregunta omitida",
                    "subject_name": "Lectura Crítica",
                    "options": [],
                    "user_selected_option": null,
                    "user_selected_id": null,
                    "correct_option_letter": "C",
                    "correct_option_id": "opt-c",
                    "is_correct": false,
                    "is_omitted": true,
                    "explanation": "Justificación oficial."
                  }
                ]
              }
            }
        """.trimIndent()

        val type = object : TypeToken<QbResponse<ExamResultsData>>() {}.type
        val parsed: QbResponse<ExamResultsData> = gson.fromJson(rawJson, type)

        assertTrue(parsed.isOk)
        val attempt = parsed.data?.attempt
        assertNotNull(attempt)
        assertEquals("8e1f0d92-5c4a-4b1e-9a8d-123456789abc", attempt?.id)
        assertEquals(50, attempt?.subject_performance?.firstOrNull()?.percent)

        val details = parsed.data?.questions_detail.orEmpty()
        assertEquals(2, details.size)
        assertEquals("A", details[0].user_selected_option)
        assertEquals("icfes/quino_01.png", details[0].resolveAllImagePaths().firstOrNull())
        assertTrue(details[1].is_omitted)
        assertNull(details[1].user_selected_option)
        assertEquals("C", details[1].correct_option_letter)
    }

    @Test
    fun `PracticeQuestionSelector excludes answered questions and keeps stimulus blocks intact`() {
        val qAnswered = QuestionDto(
            id = "q-done-1",
            order_in_group = 1,
            statement = "Ya respondida",
            student_progress = StudentQuestionProgressDto(answered = true, is_correct = false)
        )
        val qStim1A = QuestionDto(
            id = "q-stim-1a",
            stimulus_id = "stim-shared-1",
            order_in_group = 2,
            statement = "Parte 2 del texto compartido",
            student_progress = StudentQuestionProgressDto(answered = false)
        )
        val qStim1B = QuestionDto(
            id = "q-stim-1b",
            stimulus_id = "stim-shared-1",
            order_in_group = 1,
            statement = "Parte 1 del texto compartido",
            student_progress = StudentQuestionProgressDto(answered = false)
        )
        val qSingle = QuestionDto(
            id = "q-single-2",
            stimulus_id = null,
            order_in_group = 3,
            statement = "Pregunta suelta",
            student_progress = StudentQuestionProgressDto(answered = false)
        )

        val bank = listOf(qAnswered, qStim1A, qStim1B, qSingle)
        val result = PracticeQuestionSelector.selectForPractice(
            allPublished = bank,
            requestedCount = 2,
            difficultyFilter = "all",
            allowReviewIfCompleted = false
        )

        assertFalse(result.isReviewMode)
        assertEquals(4, result.totalPublished)
        assertEquals(1, result.completedCount)
        assertEquals(3, result.pendingCount)
        // Debe excluir qAnswered y mantener unido el bloque stim-shared-1 ordenado por order_in_group (1 -> 2)
        assertEquals(listOf("q-stim-1b", "q-stim-1a"), result.selectedQuestions.map { it.id })
    }

    @Test
    fun `PracticeQuestionSelector detects 100 percent completion and enables review mode only when requested`() {
        val completedBank = listOf(
            QuestionDto(
                id = "q-1",
                statement = "P1",
                student_progress = StudentQuestionProgressDto(answered = true, is_correct = true)
            ),
            QuestionDto(
                id = "q-2",
                statement = "P2",
                student_progress = StudentQuestionProgressDto(answered = true, is_correct = false)
            )
        )

        val normalAttempt = PracticeQuestionSelector.selectForPractice(
            allPublished = completedBank,
            requestedCount = 10,
            allowReviewIfCompleted = false
        )
        assertTrue(normalAttempt.selectedQuestions.isEmpty())
        assertEquals(0, normalAttempt.pendingCount)
        assertEquals(2, normalAttempt.completedCount)
        assertFalse(normalAttempt.isReviewMode)

        val reviewAttempt = PracticeQuestionSelector.selectForPractice(
            allPublished = completedBank,
            requestedCount = 10,
            allowReviewIfCompleted = true
        )
        assertEquals(2, reviewAttempt.selectedQuestions.size)
        assertTrue(reviewAttempt.isReviewMode)
    }

    @Test
    fun `ExamAttemptDto resolveRemainingSeconds protects against backend start zero bug via expires_at and duration`() {
        // 2026-12-01T13:30:00Z = 1796131800000L; expires_at 15 min later = 2026-12-01T13:45:00.000000Z
        val fakeNowMs = 1796131800000L
        val attemptFromStartBug = ExamAttemptDto(
            id = "att-start-bug",
            duration_minutes = 15,
            expires_at = "2026-12-01T13:45:00.000000Z",
            remaining_seconds = 0,
            status = "in_progress"
        )
        assertEquals(900, attemptFromStartBug.resolveRemainingSeconds(fakeNowMs))
        assertEquals(15, attemptFromStartBug.resolveRemainingMinutes(fakeNowMs))

        val attemptWithoutExpires = ExamAttemptDto(
            id = "att-fallback",
            duration_minutes = 20,
            expires_at = null,
            remaining_seconds = 0,
            status = "in_progress"
        )
        assertEquals(1200, attemptWithoutExpires.resolveRemainingSeconds(fakeNowMs))
    }

    @Test
    fun `FirebaseLoginRequest and AuthResponse match Laravel Core firebase-login contract`() {
        val req = FirebaseLoginRequest(
            firebase_token = "eyJhbGciOiJSUzI1NiIsImtpZCI6InRlc3QifQ.payload.sig",
            full_name = "QA Prueba Editada"
        )
        val reqJson = gson.toJson(req)
        assertTrue(reqJson.contains("\"firebase_token\":\"eyJhbGciOiJSUzI1NiIsImtpZCI6InRlc3QifQ.payload.sig\""))
        assertTrue(reqJson.contains("\"full_name\":\"QA Prueba Editada\""))

        val rawResponse = """
            {
              "user": {
                "id": 18,
                "full_name": "QA Prueba Editada",
                "email": "qa.e2e.movil.test@athena.local",
                "role": "student",
                "status": "active",
                "streak_days": 1
              },
              "token": "42|sanctumPlainTextTokenExample",
              "access_token": "42|sanctumPlainTextTokenExample",
              "token_type": "Bearer"
            }
        """.trimIndent()
        val parsed = gson.fromJson(rawResponse, AuthResponse::class.java)
        assertEquals(18, parsed.resolveUser()?.id)
        assertEquals("qa.e2e.movil.test@athena.local", parsed.resolveUser()?.email)
        assertEquals("42|sanctumPlainTextTokenExample", parsed.resolveToken())
    }

    @Test
    fun `ApiClient resolves emulator host and physical LAN host cleanly`() {
        assertEquals(
            "http://10.0.2.2:8000/api/",
            com.example.athena.data.api.ApiClient.resolveCoreBaseUrl(runningOnEmulator = true, lanHost = "10.183.37.233")
        )
        assertEquals(
            "http://10.0.2.2:8001/api/v1/",
            com.example.athena.data.api.ApiClient.resolveQuestionBankBaseUrl(runningOnEmulator = true, lanHost = "10.183.37.233")
        )
        assertEquals(
            "http://10.183.37.233:8000/api/",
            com.example.athena.data.api.ApiClient.resolveCoreBaseUrl(runningOnEmulator = false, lanHost = "10.183.37.233")
        )
        assertEquals(
            "http://10.183.37.233:8001/api/v1/",
            com.example.athena.data.api.ApiClient.resolveQuestionBankBaseUrl(runningOnEmulator = false, lanHost = "10.183.37.233")
        )
    }
}

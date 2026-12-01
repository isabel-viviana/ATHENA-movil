package com.example.athena.util

import com.example.athena.data.models.QuestionDto

/**
 * Selector pedagógico de preguntas para sesiones de Práctica:
 * 1. Excluye estrictamente preguntas ya respondidas (student_progress.answered == true)
 *    en sesiones normales, diferenciándolas de las preguntas pendientes.
 * 2. Mantiene unidos los bloques de preguntas que comparten un mismo estímulo (stimulus_id)
 *    respetando order_in_group sin partir nunca un texto o imagen entre sesiones.
 * 3. Si el estudiante completó el 100% del banco publicado, habilita explícitamente el Modo Repaso.
 */
object PracticeQuestionSelector {

    data class SelectionResult(
        val selectedQuestions: List<QuestionDto>,
        val totalPublished: Int,
        val pendingCount: Int,
        val completedCount: Int,
        val isReviewMode: Boolean
    )

    private data class QuestionBlock(
        val stimulusKey: String?,
        val questions: List<QuestionDto>
    ) {
        val size: Int get() = questions.size

        fun matchesDifficulty(difficulty: String?): Boolean {
            if (difficulty.isNullOrBlank() || difficulty == "all") return true
            return questions.any { it.difficulty.equals(difficulty, ignoreCase = true) }
        }
    }

    fun selectForPractice(
        allPublished: List<QuestionDto>,
        requestedCount: Int,
        difficultyFilter: String? = "all",
        allowReviewIfCompleted: Boolean = false
    ): SelectionResult {
        val totalPublished = allPublished.size
        if (totalPublished == 0) {
            return SelectionResult(
                selectedQuestions = emptyList(),
                totalPublished = 0,
                pendingCount = 0,
                completedCount = 0,
                isReviewMode = false
            )
        }

        val completedCount = allPublished.count { it.student_progress?.answered == true }
        val pendingQuestions = allPublished.filter { it.student_progress?.answered != true }
        val pendingCount = pendingQuestions.size

        // Si no hay preguntas pendientes y aún no se activó el modo repaso, devolver lista vacía
        // para que la UI informe al estudiante y le permita confirmar explícitamente el Modo Repaso.
        val isReviewMode: Boolean
        val sourcePool: List<QuestionDto>
        if (pendingCount > 0 && !allowReviewIfCompleted) {
            isReviewMode = false
            sourcePool = pendingQuestions
        } else if (allowReviewIfCompleted) {
            isReviewMode = true
            sourcePool = allPublished
        } else {
            return SelectionResult(
                selectedQuestions = emptyList(),
                totalPublished = totalPublished,
                pendingCount = 0,
                completedCount = completedCount,
                isReviewMode = false
            )
        }

        val blocks = buildStimulusBlocks(sourcePool)
        val normalizedDifficulty = difficultyFilter?.lowercase()?.trim()

        val orderedBlocks = if (!normalizedDifficulty.isNullOrEmpty() && normalizedDifficulty != "all") {
            val matching = blocks.filter { it.matchesDifficulty(normalizedDifficulty) }
            val remaining = blocks.filterNot { it.matchesDifficulty(normalizedDifficulty) }
            matching + remaining
        } else {
            blocks
        }

        val target = if (requestedCount <= 0) sourcePool.size else requestedCount.coerceAtMost(sourcePool.size)
        val chosen = mutableListOf<QuestionDto>()

        for (block in orderedBlocks) {
            if (chosen.isEmpty()) {
                // Siempre incluir íntegro el primer bloque aunque supere ligeramente el conteo mínimo,
                // para jamás cortar un estímulo a la mitad.
                chosen.addAll(block.questions)
                if (chosen.size >= target) break
            } else if (chosen.size + block.size <= target) {
                chosen.addAll(block.questions)
                if (chosen.size >= target) break
            } else {
                // Si agregar este bloque excedería el límite pero llevamos muy pocas preguntas (< 60% de la meta)
                // y no hay bloques individuales más pequeños adelante, evaluamos primero si caben bloques sueltos.
                continue
            }
        }

        return SelectionResult(
            selectedQuestions = chosen,
            totalPublished = totalPublished,
            pendingCount = pendingCount,
            completedCount = completedCount,
            isReviewMode = isReviewMode
        )
    }

    private fun buildStimulusBlocks(questions: List<QuestionDto>): List<QuestionBlock> {
        val blocks = mutableListOf<QuestionBlock>()
        val groupedByStimulus = LinkedHashMap<String, MutableList<QuestionDto>>()

        // Conservar el orden natural del cuadernillo agrupando preguntas que comparten stimulus_id
        for (q in questions) {
            val stimKey = q.resolveStimulusGroupKey()
            if (stimKey != null) {
                groupedByStimulus.getOrPut(stimKey) { mutableListOf() }.add(q)
            }
        }

        val emittedStimuli = HashSet<String>()
        for (q in questions) {
            val stimKey = q.resolveStimulusGroupKey()
            if (stimKey == null) {
                blocks.add(QuestionBlock(null, listOf(q)))
            } else if (emittedStimuli.add(stimKey)) {
                val group = groupedByStimulus[stimKey].orEmpty()
                    .sortedWith(compareBy<QuestionDto> { it.order_in_group ?: Int.MAX_VALUE }.thenBy { it.order ?: Int.MAX_VALUE })
                blocks.add(QuestionBlock(stimKey, group))
            }
        }

        return blocks
    }
}

package ru.gigaassist.assist

import android.app.assist.AssistStructure
import android.view.View
import java.lang.StringBuilder

/**
 * Утилита для рекурсивного обхода AssistStructure и сборки текстового контекста экрана.
 * Согласно решению п. 4 документации: текст view-иерархии передается ВСЕГДА.
 * Скриншот передается опционально (реализуется отдельно в сервисе).
 */
object AssistStructureParser {

    /**
     * Собирает контекст экрана из структуры окна.
     * Возвращает строку, содержащую название пакета, заголовок окна и тексты элементов.
     */
    fun parseStructure(structure: AssistStructure): String {
        val sb = StringBuilder()

        // Информация о пакете приложения
        val windowNodeCount = structure.windowNodeCount
        sb.appendLine("=== Context of screen ===")
        sb.appendLine("Windows count: $windowNodeCount")
        sb.appendLine()

        // Обход всех окон
        for (i in 0 until windowNodeCount) {
            val windowNode = structure.getWindowNodeAt(i)
            val title = windowNode.title?.toString() ?: "Без заголовка"
            sb.appendLine("--- Окно: $title ---")
            traverseViewNode(windowNode.rootViewNode, sb, 0)
            sb.appendLine()
        }

        return sb.toString()
    }

    /**
     * Рекурсивный обход узла View.
     */
    private fun traverseViewNode(node: AssistStructure.ViewNode, sb: StringBuilder, depth: Int) {
        val indent = "  ".repeat(depth)

        // Извлекаем текстовые атрибуты
        val text = node.text?.toString()
        val hint = node.hint?.toString()
        val contentDesc = node.contentDescription?.toString()
        val className = node.className?.toString() ?: "View"

        // Формируем описание элемента
        sb.append("$indent[$className]")
        if (!text.isNullOrEmpty()) sb.append(" text=\"$text\"")
        if (!hint.isNullOrEmpty()) sb.append(" hint=\"$hint\"")
        if (!contentDesc.isNullOrEmpty()) sb.append(" desc=\"$contentDesc\"")
        sb.appendLine()

        // Рекурсивно обходим дочерние элементы
        val childCount = node.childCount
        for (j in 0 until childCount) {
            traverseViewNode(node.getChildAt(j), sb, depth + 1)
        }
    }
}
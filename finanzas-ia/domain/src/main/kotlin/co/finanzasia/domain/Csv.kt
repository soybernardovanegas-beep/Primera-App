package co.finanzasia.domain

import java.math.BigDecimal

object Csv {
    private val HEADER = listOf(
        "ID", "Tipo", "Estado", "Fecha", "Hora", "Valor original", "Moneda", "Tasa a COP", "Valor COP",
        "Descripción", "Categoría", "Subcategoría", "Cuenta", "Cuenta destino", "Medio de pago",
        "Tipo de gasto", "Fuente", "Etiquetas", "Notas",
    )

    /** CSV con ";" y BOM, que Excel en español abre directamente. */
    fun export(movements: List<Movement>, categories: List<Category>, accounts: List<Account>): String {
        val categoryNames = categories.associate { it.id to it.name }
        val accountNames = accounts.associate { it.id to it.name }
        val rows = movements.sortedWith(compareBy({ it.date }, { it.minuteOfDay })).map { m ->
            listOf(
                m.id, m.type.label,
                if (m.status == TxStatus.COMPLETED) "Confirmado" else "Pendiente",
                Periods.DATE.format(m.date),
                "%02d:%02d".format(m.minuteOfDay / 60, m.minuteOfDay % 60),
                decimal(m.amountMinor), m.currency, m.rateToCop.replace('.', ','), decimal(m.amountCopMinor),
                m.description, categoryNames[m.categoryId].orEmpty(), m.subcategory,
                accountNames[m.accountId].orEmpty(), accountNames[m.toAccountId].orEmpty(),
                m.paymentMethod?.label.orEmpty(), m.expenseKind?.label.orEmpty(), m.source,
                m.tags.joinToString(", "), m.notes,
            )
        }
        return "\uFEFF" + (listOf(HEADER) + rows).joinToString("") { row ->
            row.joinToString(";", postfix = "\r\n") { escape(it) }
        }
    }

    private fun decimal(minor: Long) = BigDecimal.valueOf(minor, 2).toPlainString().replace('.', ',')

    private fun escape(value: String): String {
        // Evita que Excel ejecute como fórmula un texto escrito por el usuario o importado.
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@') && !value.matches(Regex("-?\\d+(,\\d+)?"))) "'$value" else value
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else safe
    }
}

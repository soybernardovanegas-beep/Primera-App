package co.finanzasia.domain

object Validation {
    /** Mensaje de error para mostrar, o null si el movimiento es válido. */
    fun check(m: Movement): String? = when {
        m.amountMinor <= 0 || m.amountCopMinor <= 0 -> "Escribe un valor mayor que cero."
        m.accountId.isBlank() -> "Elige una cuenta."
        m.type == TxType.TRANSFER && m.toAccountId.isNullOrBlank() -> "Elige la cuenta de destino."
        m.type == TxType.TRANSFER && m.toAccountId == m.accountId -> "Las dos cuentas deben ser diferentes."
        m.type != TxType.TRANSFER && m.categoryId.isNullOrBlank() -> "Elige una categoría."
        else -> null
    }
}

package com.studentpay.manager.domain

/** What one student still owes: the unpaid months, and those months x the current monthly fee. */
data class StudentOutstanding(val student: Student, val months: List<Period>, val amount: Long)

data class OutstandingSummary(
    val students: List<StudentOutstanding>,
    val totalMonths: Int,
    val totalAmount: Long,
)

/**
 * Money not yet collected, month by month, from each student's billing start up to what would be collected today.
 *
 * "Up to today" follows the payment type: a Type A student owes this month's fee already, a Type B student owes
 * up to last month (this month's fee is collected next month). Amounts use the CURRENT monthly fee, because what
 * an unpaid month will cost is not recorded anywhere yet. Deleted students owe nothing.
 */
object Outstanding {
    /** Safety cap so a wrong billing start can never make the app loop over centuries. */
    private const val MAX_MONTHS = 600

    fun compute(students: List<Student>, payments: Collection<Payment>, today: Period): OutstandingSummary {
        val index = PaidIndex(payments)
        val firstPayment = HashMap<Long, Int>()
        for (p in payments) firstPayment.merge(p.studentId, p.period.index) { a, b -> minOf(a, b) }

        val list = students.asSequence()
            .filter { !it.isDeleted }
            .mapNotNull { s -> forStudent(s, index, firstPayment[s.id], today) }
            .sortedWith(compareByDescending<StudentOutstanding> { it.amount }.thenBy { it.student.name })
            .toList()
        return OutstandingSummary(list, list.sumOf { it.months.size }, list.sumOf { it.amount })
    }

    /** Null when the student owes nothing. */
    fun forStudent(student: Student, index: PaidIndex, firstPaymentIndex: Int?, today: Period): StudentOutstanding? {
        val start = student.billingStart?.index ?: firstPaymentIndex ?: return null
        val last = PaymentRules.targetPeriod(student.type, today.month, today.year).index
        if (start > last) return null
        val from = maxOf(start, last - MAX_MONTHS + 1)
        val due = (from..last).map { Period.fromIndex(it) }.filter { !index.isPaid(student.id, it) }
        if (due.isEmpty()) return null
        return StudentOutstanding(student, due, due.size.toLong() * student.monthlyFee)
    }
}

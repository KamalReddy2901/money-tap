package app.moneytap.core.budget

/**
 * Optional budgets. Nothing here is imposed by default: a null limit means "no budget".
 * A daily *target* is a limit the owner chose; the *average* per day is a separate,
 * descriptive figure (see LedgerMath.averagePerDay) and is never labelled as a limit.
 */
object BudgetMath {
    enum class Level { NONE, OK, WARNING, OVER }

    data class Status(
        val limitPaise: Long?,
        val spentPaise: Long,
        val level: Level,
        /** limit - spent; negative when over. Null without a limit. */
        val remainingPaise: Long?,
        /** 0..1000 permille of the limit used, capped at 1000 for drawing rings. Null without a limit. */
        val usedPermille: Int?,
    )

    fun status(spentPaise: Long, limitPaise: Long?, warnAtPercent: Int = 80): Status {
        require(warnAtPercent in 1..100)
        if (limitPaise == null || limitPaise <= 0) return Status(null, spentPaise, Level.NONE, null, null)
        val spent = spentPaise.coerceAtLeast(0)
        val permille = ((spent * 1000) / limitPaise).coerceAtMost(1000).toInt()
        val level = when {
            spent > limitPaise -> Level.OVER
            spent * 100 >= limitPaise * warnAtPercent -> Level.WARNING
            else -> Level.OK
        }
        return Status(limitPaise, spentPaise, level, limitPaise - spentPaise, permille)
    }

    /**
     * Suggested even pace for the rest of the month: what is left divided by days left
     * (including today). Floors at zero. Descriptive only.
     */
    fun pacePerDay(monthlyLimitPaise: Long, monthSpentPaise: Long, daysLeftIncludingToday: Int): Long {
        require(daysLeftIncludingToday > 0)
        val left = (monthlyLimitPaise - monthSpentPaise).coerceAtLeast(0)
        return left / daysLeftIncludingToday
    }
}

package com.example.data

enum class WorkbookTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentIndex: Int,
) {
    MONTHLY_BUDGET(
        id = "monthly_budget",
        title = "Monthly Budget",
        subtitle = "Income, expenses & SUM formula",
        accentIndex = 0,
    ),
    BILL_INVOICE(
        id = "bill_invoice",
        title = "Bill / Invoice",
        subtitle = "Qty × Rate ledger with Total",
        accentIndex = 1,
    ),
    EXPENSE_TRACKER(
        id = "expense_tracker",
        title = "Daily Expenses",
        subtitle = "Date, item, category & total",
        accentIndex = 2,
    ),
    ATTENDANCE(
        id = "attendance",
        title = "Attendance Sheet",
        subtitle = "Weekly P/A roster with notes",
        accentIndex = 3,
    );

    fun buildCells(sheetId: Long): List<CellEntity> = when (this) {
        MONTHLY_BUDGET -> listOf(
            CellEntity(sheetId, 0, 0, "Category", isBold = true, bgTint = 1),
            CellEntity(sheetId, 0, 1, "Planned", isBold = true, align = CellAlign.RIGHT, bgTint = 1),
            CellEntity(sheetId, 0, 2, "Actual", isBold = true, align = CellAlign.RIGHT, bgTint = 1),
            CellEntity(sheetId, 0, 3, "Difference", isBold = true, align = CellAlign.RIGHT, bgTint = 1),

            CellEntity(sheetId, 1, 0, "Rent / Housing"),
            CellEntity(sheetId, 1, 1, "12000", align = CellAlign.RIGHT),
            CellEntity(sheetId, 1, 2, "12000", align = CellAlign.RIGHT),
            CellEntity(sheetId, 1, 3, "=B2-C2", align = CellAlign.RIGHT),

            CellEntity(sheetId, 2, 0, "Groceries"),
            CellEntity(sheetId, 2, 1, "6000", align = CellAlign.RIGHT),
            CellEntity(sheetId, 2, 2, "5450", align = CellAlign.RIGHT),
            CellEntity(sheetId, 2, 3, "=B3-C3", align = CellAlign.RIGHT),

            CellEntity(sheetId, 3, 0, "Transport / Fuel"),
            CellEntity(sheetId, 3, 1, "2500", align = CellAlign.RIGHT),
            CellEntity(sheetId, 3, 2, "2100", align = CellAlign.RIGHT),
            CellEntity(sheetId, 3, 3, "=B4-C4", align = CellAlign.RIGHT),

            CellEntity(sheetId, 4, 0, "Bills & Recharge"),
            CellEntity(sheetId, 4, 1, "1800", align = CellAlign.RIGHT),
            CellEntity(sheetId, 4, 2, "1950", align = CellAlign.RIGHT),
            CellEntity(sheetId, 4, 3, "=B5-C5", align = CellAlign.RIGHT),

            CellEntity(sheetId, 5, 0, "Savings"),
            CellEntity(sheetId, 5, 1, "5000", align = CellAlign.RIGHT),
            CellEntity(sheetId, 5, 2, "5000", align = CellAlign.RIGHT),
            CellEntity(sheetId, 5, 3, "=B6-C6", align = CellAlign.RIGHT),

            CellEntity(sheetId, 6, 0, "Total", isBold = true, bgTint = 2),
            CellEntity(sheetId, 6, 1, "=SUM(B2:B6)", isBold = true, align = CellAlign.RIGHT, bgTint = 2),
            CellEntity(sheetId, 6, 2, "=SUM(C2:C6)", isBold = true, align = CellAlign.RIGHT, bgTint = 2),
            CellEntity(sheetId, 6, 3, "=SUM(D2:D6)", isBold = true, align = CellAlign.RIGHT, bgTint = 2),

            CellEntity(sheetId, 7, 0, "Average", isBold = true),
            CellEntity(sheetId, 7, 1, "=ROUND(AVERAGE(B2:B6),0)", align = CellAlign.RIGHT),
            CellEntity(sheetId, 7, 2, "=ROUND(AVERAGE(C2:C6),0)", align = CellAlign.RIGHT),
        )

        BILL_INVOICE -> listOf(
            CellEntity(sheetId, 0, 0, "Item Description", isBold = true, bgTint = 3),
            CellEntity(sheetId, 0, 1, "Qty", isBold = true, align = CellAlign.CENTER, bgTint = 3),
            CellEntity(sheetId, 0, 2, "Rate", isBold = true, align = CellAlign.RIGHT, bgTint = 3),
            CellEntity(sheetId, 0, 3, "Amount", isBold = true, align = CellAlign.RIGHT, bgTint = 3),

            CellEntity(sheetId, 1, 0, "Notebook Register"),
            CellEntity(sheetId, 1, 1, "5", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 2, "120", align = CellAlign.RIGHT),
            CellEntity(sheetId, 1, 3, "=B2*C2", align = CellAlign.RIGHT),

            CellEntity(sheetId, 2, 0, "Gel Pen Pack"),
            CellEntity(sheetId, 2, 1, "3", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 2, "85", align = CellAlign.RIGHT),
            CellEntity(sheetId, 2, 3, "=B3*C3", align = CellAlign.RIGHT),

            CellEntity(sheetId, 3, 0, "File Folder Set"),
            CellEntity(sheetId, 3, 1, "2", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 2, "150", align = CellAlign.RIGHT),
            CellEntity(sheetId, 3, 3, "=B4*C4", align = CellAlign.RIGHT),

            CellEntity(sheetId, 5, 2, "Subtotal", isBold = true, align = CellAlign.RIGHT),
            CellEntity(sheetId, 5, 3, "=SUM(D2:D4)", isBold = true, align = CellAlign.RIGHT),

            CellEntity(sheetId, 6, 2, "Tax (5%)", align = CellAlign.RIGHT),
            CellEntity(sheetId, 6, 3, "=ROUND(D6*0.05,2)", align = CellAlign.RIGHT),

            CellEntity(sheetId, 7, 0, "Grand Total", isBold = true, bgTint = 1),
            CellEntity(sheetId, 7, 1, "", bgTint = 1),
            CellEntity(sheetId, 7, 2, "Payable", isBold = true, align = CellAlign.RIGHT, bgTint = 1),
            CellEntity(sheetId, 7, 3, "=D6+D7", isBold = true, align = CellAlign.RIGHT, bgTint = 1),
        )

        EXPENSE_TRACKER -> listOf(
            CellEntity(sheetId, 0, 0, "Date", isBold = true, bgTint = 4),
            CellEntity(sheetId, 0, 1, "Item", isBold = true, bgTint = 4),
            CellEntity(sheetId, 0, 2, "Mode", isBold = true, align = CellAlign.CENTER, bgTint = 4),
            CellEntity(sheetId, 0, 3, "Amount", isBold = true, align = CellAlign.RIGHT, bgTint = 4),

            CellEntity(sheetId, 1, 0, "01 Mon"),
            CellEntity(sheetId, 1, 1, "Tea & Snacks"),
            CellEntity(sheetId, 1, 2, "Cash", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 3, "80", align = CellAlign.RIGHT),

            CellEntity(sheetId, 2, 0, "02 Tue"),
            CellEntity(sheetId, 2, 1, "Auto / Metro"),
            CellEntity(sheetId, 2, 2, "UPI", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 3, "140", align = CellAlign.RIGHT),

            CellEntity(sheetId, 3, 0, "03 Wed"),
            CellEntity(sheetId, 3, 1, "Vegetables"),
            CellEntity(sheetId, 3, 2, "Cash", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 3, "320", align = CellAlign.RIGHT),

            CellEntity(sheetId, 4, 0, "04 Thu"),
            CellEntity(sheetId, 4, 1, "Pharmacy"),
            CellEntity(sheetId, 4, 2, "UPI", align = CellAlign.CENTER),
            CellEntity(sheetId, 4, 3, "260", align = CellAlign.RIGHT),

            CellEntity(sheetId, 6, 0, "Total Spent", isBold = true, bgTint = 2),
            CellEntity(sheetId, 6, 1, "", bgTint = 2),
            CellEntity(sheetId, 6, 2, "=COUNTA(D2:D5)&\"\"", align = CellAlign.CENTER, bgTint = 2),
            CellEntity(sheetId, 6, 3, "=SUM(D2:D5)", isBold = true, align = CellAlign.RIGHT, bgTint = 2),
        ).map {
            // Keep count clean without string concat operator
            if (it.rowIndex == 6 && it.colIndex == 2) it.copy(rawValue = "=COUNT(D2:D5)") else it
        }

        ATTENDANCE -> listOf(
            CellEntity(sheetId, 0, 0, "Name", isBold = true, bgTint = 2),
            CellEntity(sheetId, 0, 1, "Mon", isBold = true, align = CellAlign.CENTER, bgTint = 2),
            CellEntity(sheetId, 0, 2, "Tue", isBold = true, align = CellAlign.CENTER, bgTint = 2),
            CellEntity(sheetId, 0, 3, "Wed", isBold = true, align = CellAlign.CENTER, bgTint = 2),
            CellEntity(sheetId, 0, 4, "Thu", isBold = true, align = CellAlign.CENTER, bgTint = 2),
            CellEntity(sheetId, 0, 5, "Fri", isBold = true, align = CellAlign.CENTER, bgTint = 2),
            CellEntity(sheetId, 0, 6, "Days", isBold = true, align = CellAlign.CENTER, bgTint = 1),

            CellEntity(sheetId, 1, 0, "Person 1"),
            CellEntity(sheetId, 1, 1, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 2, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 3, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 4, "0", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 5, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 1, 6, "=SUM(B2:F2)", isBold = true, align = CellAlign.CENTER, bgTint = 1),

            CellEntity(sheetId, 2, 0, "Person 2"),
            CellEntity(sheetId, 2, 1, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 2, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 3, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 4, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 5, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 2, 6, "=SUM(B3:F3)", isBold = true, align = CellAlign.CENTER, bgTint = 1),

            CellEntity(sheetId, 3, 0, "Person 3"),
            CellEntity(sheetId, 3, 1, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 2, "0", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 3, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 4, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 5, "1", align = CellAlign.CENTER),
            CellEntity(sheetId, 3, 6, "=SUM(B4:F4)", isBold = true, align = CellAlign.CENTER, bgTint = 1),

            CellEntity(sheetId, 5, 0, "Total Present", isBold = true, bgTint = 4),
            CellEntity(sheetId, 5, 1, "=SUM(B2:B4)", isBold = true, align = CellAlign.CENTER, bgTint = 4),
            CellEntity(sheetId, 5, 2, "=SUM(C2:C4)", isBold = true, align = CellAlign.CENTER, bgTint = 4),
            CellEntity(sheetId, 5, 3, "=SUM(D2:D4)", isBold = true, align = CellAlign.CENTER, bgTint = 4),
            CellEntity(sheetId, 5, 4, "=SUM(E2:E4)", isBold = true, align = CellAlign.CENTER, bgTint = 4),
            CellEntity(sheetId, 5, 5, "=SUM(F2:F4)", isBold = true, align = CellAlign.CENTER, bgTint = 4),
            CellEntity(sheetId, 5, 6, "=SUM(G2:G4)", isBold = true, align = CellAlign.CENTER, bgTint = 1),
        )
    }

    fun defaultNoteText(): String = when (this) {
        MONTHLY_BUDGET -> "☐ Review utility bills before 10th\n☐ Set aside emergency savings\n\nNotes:\nTrack cash expenses daily in Sheet 1."
        BILL_INVOICE -> "Customer Name:\nPhone:\nDue Date:\n\nTerms:\nThank you for your business!"
        EXPENSE_TRACKER -> "Weekly Target: 2500\n\n☐ Check UPI statement\n☐ Add cash receipts"
        ATTENDANCE -> "Legend: 1 = Present, 0 = Absent\n\nRemarks:\nUpdate totals at end of week."
    }
}

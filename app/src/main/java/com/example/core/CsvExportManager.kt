package com.example.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.Business
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SubscriptionPayment
import com.example.data.model.Supplier
import com.example.data.model.SupportTicket
import java.io.File

object CsvExportManager {

    private fun csvCell(raw: Any?): String {
        val text = raw?.toString().orEmpty()
        // Prevent CSV formula injection in Excel / Google Sheets
        val safe = if (text.isNotEmpty() && text[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$text"
        } else {
            text
        }
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun csvRow(vararg values: Any?): String = values.joinToString(",") { csvCell(it) }

    private fun writeAndShare(context: Context, fileName: String, content: String, subject: String): Result<Unit> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val file = File(exportDir, safeName)
            // UTF-8 BOM so Microsoft Excel renders symbols cleanly
            file.writeText("\uFEFF$content", Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, subject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportProductsCsv(context: Context, businessName: String, products: List<Product>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(
            csvRow(
                "Name", "SKU", "Barcode", "Category", "Unit",
                "Purchase Price (PKR)", "Retail Price (PKR)", "Wholesale Price (PKR)",
                "Stock Qty", "Min Stock Alert", "Batch #", "Expiry Date", "Active"
            )
        )
        products.forEach { p ->
            sb.appendLine(
                csvRow(
                    p.name, p.sku, p.barcode, p.category, p.unit,
                    p.purchasePrice, p.retailPrice, p.wholesalePrice,
                    p.stockQty, p.minStock, p.batchNumber, p.expiryDate, p.active
                )
            )
        }
        return writeAndShare(
            context,
            "atpos_products_${todayDayKey()}.csv",
            sb.toString(),
            "$businessName - Products Catalog CSV"
        )
    }

    fun exportSalesCsv(context: Context, businessName: String, sales: List<Sale>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(
            csvRow(
                "Invoice #", "Date", "Customer", "Cashier", "Items Count",
                "Subtotal", "Discount", "Tax", "Grand Total", "Cost", "Gross Profit",
                "Paid", "Due", "Returned", "Payment Method", "Status"
            )
        )
        sales.forEach { s ->
            sb.appendLine(
                csvRow(
                    s.invoiceNumber,
                    s.dayKey.ifBlank { formatTimestampDate(s.createdAt?.toDate()) },
                    s.customerName,
                    s.cashierName,
                    s.items.size,
                    s.subtotal,
                    s.discountAmount,
                    s.taxAmount,
                    s.grandTotal,
                    s.totalCost,
                    s.grossProfit,
                    s.paidAmount,
                    s.dueAmount,
                    s.returnedAmount,
                    s.paymentMethod,
                    s.paymentStatus
                )
            )
        }
        return writeAndShare(
            context,
            "atpos_sales_${todayDayKey()}.csv",
            sb.toString(),
            "$businessName - Sales Report CSV"
        )
    }

    fun exportExpensesCsv(context: Context, businessName: String, expenses: List<Expense>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(csvRow("Date", "Title", "Category", "Amount (PKR)", "Account Type", "Payment Method", "Notes"))
        expenses.forEach { e ->
            sb.appendLine(csvRow(e.dayKey, e.title, e.category, e.amount, e.accountType, e.paymentMethod, e.notes))
        }
        return writeAndShare(
            context,
            "atpos_expenses_${todayDayKey()}.csv",
            sb.toString(),
            "$businessName - Expenses CSV"
        )
    }

    fun exportCustomersCsv(context: Context, businessName: String, customers: List<Customer>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(csvRow("Name", "Phone", "Address", "Opening Balance", "Current Balance (PKR)", "Credit Limit", "Notes"))
        customers.forEach { c ->
            sb.appendLine(csvRow(c.name, c.phone, c.address, c.openingBalance, c.currentBalance, c.creditLimit, c.notes))
        }
        return writeAndShare(
            context,
            "atpos_customers_khata_${todayDayKey()}.csv",
            sb.toString(),
            "$businessName - Customers Khata CSV"
        )
    }

    fun exportSuppliersCsv(context: Context, businessName: String, suppliers: List<Supplier>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(csvRow("Name", "Company", "Phone", "Address", "Opening Balance", "Current Payable (PKR)", "Notes"))
        suppliers.forEach { s ->
            sb.appendLine(csvRow(s.name, s.company, s.phone, s.address, s.openingBalance, s.currentBalance, s.notes))
        }
        return writeAndShare(
            context,
            "atpos_suppliers_khata_${todayDayKey()}.csv",
            sb.toString(),
            "$businessName - Suppliers Khata CSV"
        )
    }

    fun exportAdminBusinessesCsv(context: Context, businesses: List<Business>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(
            csvRow(
                "Business ID", "Name", "Type", "City", "Phone", "Address",
                "Plan", "Subscription Status", "Business Status",
                "Products", "Staff", "Subscription Ends", "Created At"
            )
        )
        businesses.forEach { b ->
            sb.appendLine(
                csvRow(
                    b.id, b.name, b.businessType, b.city, b.phone, b.address,
                    b.planId, b.subscriptionStatus, b.businessStatus,
                    b.productCount, b.staffCount,
                    b.subscriptionEndsAt?.toDate()?.let { formatTimestampDate(it) }.orEmpty(),
                    formatTimestampDate(b.createdAt?.toDate())
                )
            )
        }
        return writeAndShare(
            context,
            "atpos_admin_businesses_${todayDayKey()}.csv",
            sb.toString(),
            "AT POS TRADER Admin - All Businesses CSV"
        )
    }

    fun exportAdminPaymentsCsv(context: Context, payments: List<SubscriptionPayment>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(
            csvRow(
                "Payment ID", "Business", "Plan", "Cycle", "Amount (PKR)",
                "Method", "Transaction ID", "Sender Note", "Status", "Admin Note", "Date"
            )
        )
        payments.forEach { p ->
            sb.appendLine(
                csvRow(
                    p.id, p.businessName, p.planId, p.billingCycle, p.amountPkr,
                    p.paymentMethod, p.transactionId, p.notes, p.status, p.adminNote,
                    formatTimestampDate(p.createdAt?.toDate())
                )
            )
        }
        return writeAndShare(
            context,
            "atpos_admin_payments_${todayDayKey()}.csv",
            sb.toString(),
            "AT POS TRADER Admin - Subscription Payments CSV"
        )
    }

    fun exportAdminTicketsCsv(context: Context, tickets: List<SupportTicket>): Result<Unit> {
        val sb = StringBuilder()
        sb.appendLine(
            csvRow("Ticket ID", "Business", "Subject", "Message", "Status", "Admin Reply", "Date")
        )
        tickets.forEach { t ->
            sb.appendLine(
                csvRow(
                    t.id, t.businessName, t.subject, t.message, t.status, t.adminReply,
                    formatTimestampDate(t.createdAt?.toDate())
                )
            )
        }
        return writeAndShare(
            context,
            "atpos_admin_tickets_${todayDayKey()}.csv",
            sb.toString(),
            "AT POS TRADER Admin - Support Tickets CSV"
        )
    }
}

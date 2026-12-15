package com.example.rtconnect.data.network

import com.google.gson.annotations.SerializedName

data class UserAccountDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("email")
    val email: String,

    @SerializedName("phone_number")
    val phoneNumber: String? = null,

    @SerializedName("password")
    val password: String,

    @SerializedName("full_name")
    val fullName: String,

    @SerializedName("role")
    val role: String = "WARGA",

    @SerializedName("family_id")
    val familyId: String? = null,

    @SerializedName("blok_rumah")
    val blokRumah: String? = null,

    @SerializedName("created_at")
    val createdAt: String? = null
)

data class FamilyDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("kk_number")
    val kkNumber: String,

    @SerializedName("head_name", alternate = ["head_of_family_name"])
    val headOfFamilyName: String,

    @SerializedName("block_number", alternate = ["address_block"])
    val addressBlock: String,

    @SerializedName("rt_rw")
    val rtRw: String? = "006/001",

    @SerializedName("economic_status")
    val economicStatus: String = "REGULER",

    @SerializedName("member_count")
    val memberCount: Int = 1,

    @SerializedName("phone_number")
    val phoneNumber: String,

    @SerializedName("account_status")
    val accountStatus: String = "AKTIF",

    @SerializedName("is_active")
    val isActive: Boolean = true,

    @SerializedName("custom_tarif_nominal")
    val customTarifNominal: Long? = null,

    @SerializedName("catatan_tarif")
    val catatanTarif: String? = null,

    @SerializedName("created_at")
    val createdAt: String? = null,

    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class WasteCategoryDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("name")
    val name: String,

    @SerializedName("monthly_fee", alternate = ["amount"])
    val amount: Double,

    @SerializedName("description")
    val description: String? = null,

    @SerializedName("is_active")
    val isActive: Boolean = true
)

data class ReportDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("reporter_id")
    val reporterId: String? = null,

    @SerializedName("family_id")
    val familyId: String? = null,

    @SerializedName("reporter_name")
    val reporterName: String = "Warga RT 06",

    @SerializedName("title")
    val title: String,

    @SerializedName("category")
    val category: String,

    @SerializedName("description")
    val description: String,

    @SerializedName("location")
    val location: String,

    @SerializedName("photo_url")
    val photoUrl: String? = null,

    @SerializedName("status")
    val status: String = "BARU",

    @SerializedName("admin_response")
    val adminResponse: String? = null,

    @SerializedName("created_at")
    val createdAt: String? = null
)

data class AnnouncementDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("author_id")
    val authorId: String? = null,

    @SerializedName("title")
    val title: String,

    @SerializedName("content")
    val content: String,

    @SerializedName("event_date")
    val eventDate: String? = null,

    @SerializedName("event_time")
    val eventTime: String? = null,

    @SerializedName("location")
    val location: String? = null,

    @SerializedName("photo_url")
    val photoUrl: String? = null,

    @SerializedName("is_important")
    val isImportant: Boolean = false,

    @SerializedName("is_published")
    val isPublished: Boolean = true
)

data class WasteBillDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("family_id")
    val familyId: String? = null,

    @SerializedName("category_id")
    val categoryId: String? = null,

    @SerializedName("title")
    val title: String = "Iuran Sampah November 2026",

    @SerializedName("period_month")
    val periodMonth: Int,

    @SerializedName("period_year")
    val periodYear: Int,

    @SerializedName("period_name")
    val periodName: String = "November 2026",

    @SerializedName("amount")
    val amount: Double,

    @SerializedName("due_date")
    val dueDate: String,

    @SerializedName("status")
    val status: String = "BELUM_DIBAYAR",

    @SerializedName("paid_at")
    val paidAt: String? = null,

    @SerializedName("payment_method")
    val paymentMethod: String? = null,

    @SerializedName("recorded_by")
    val recordedBy: String? = null
)

data class PaymentDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("bill_id")
    val billId: String? = null,

    @SerializedName("family_id")
    val familyId: String? = null,

    @SerializedName("merchant_order_id")
    val merchantOrderId: String? = null,

    @SerializedName("amount")
    val amount: Double,

    @SerializedName("payment_method")
    val paymentMethod: String,

    @SerializedName("status")
    val status: String = "LUNAS",

    @SerializedName("paid_at", alternate = ["payment_date"])
    val paymentDate: String? = null,

    @SerializedName("proof_url", alternate = ["receipt_image_url"])
    val receiptImageUrl: String? = null,

    @SerializedName("recorded_by")
    val recordedBy: String? = null
)

data class SocialAssistanceProgramDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("name")
    val name: String,

    @SerializedName("period")
    val period: String,

    @SerializedName("criteria")
    val criteria: String,

    @SerializedName("quota")
    val quota: Int = 0,

    @SerializedName("status")
    val status: String = "Aktif",

    @SerializedName("is_active")
    val isActive: Boolean = true
)

data class SocialAssistanceRecipientDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("program_id")
    val programId: String,

    @SerializedName("family_id")
    val familyId: String? = null,

    @SerializedName("recipient_name")
    val recipientName: String = "Warga RT",

    @SerializedName("nik")
    val nik: String? = null,

    @SerializedName("block_number")
    val blockNumber: String? = null,

    @SerializedName("status", alternate = ["disbursement_status"])
    val disbursementStatus: String = "Diverifikasi",

    @SerializedName("distributed_at", alternate = ["disbursed_at"])
    val disbursedAt: String? = null,

    @SerializedName("notes")
    val notes: String? = null
)

data class ActivityLogDto(
    @SerializedName("id")
    val id: String? = null,

    @SerializedName("admin_id")
    val adminId: String? = null,

    @SerializedName("action")
    val action: String,

    @SerializedName("target_table")
    val targetTable: String,

    @SerializedName("target_id")
    val targetId: String? = null,

    @SerializedName("actor_name")
    val actorName: String? = null,

    @SerializedName("category")
    val category: String? = "ADMINISTRASI",

    @SerializedName("priority")
    val priority: String? = "LOW",

    @SerializedName("description")
    val description: String? = null,

    @SerializedName("before_data")
    val beforeData: String? = null,

    @SerializedName("after_data")
    val afterData: String? = null,

    @SerializedName("details")
    val details: Map<String, @JvmSuppressWildcards Any?>? = null,

    @SerializedName("created_at")
    val createdAt: String? = null
)


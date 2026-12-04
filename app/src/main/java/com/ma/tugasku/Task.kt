package com.ma.tugasku

import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName

/**
 * Model data tugas. Nama properti harus sama dengan nama field di Firestore.
 *
 * - [id] tidak ikut ditulis ke Firestore (dikeluarkan dengan @get:Exclude),
 *   nilainya diisi dari document.id setelah dokumen dibaca.
 * - [isDone] diberi @get:PropertyName supaya nama field di Firestore tetap "isDone"
 *   (properti Kotlin berawalan `is` dibaca JavaBean sebagai `done`).
 */
data class Task(
    @get:Exclude
    var id: String = "",

    var userId: String = "",

    var title: String = "",

    var course: String = "",

    /** Epoch milidetik; 00:00 pada tanggal deadline. */
    var deadline: Long = System.currentTimeMillis(),

    @get:PropertyName("isDone")
    @set:PropertyName("isDone")
    var isDone: Boolean = false,

    var createdAt: Long = System.currentTimeMillis()
)

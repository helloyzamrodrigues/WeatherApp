package com.weatherapp.db.fb

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

class FBDatabase {

    private val auth = Firebase.auth
    private val db = Firebase.firestore

    val user: Flow<FBUser>
        get()  {
            if (auth.currentUser == null) return emptyFlow()
            return db.collection("users")
                .document(auth.currentUser!!.uid)
                .snapshots().map { it.toObject(FBUser::class.java)!! }
        }

    val cities: Flow<List<FBCity>>
        get() {
            if (auth.currentUser == null) return emptyFlow()
            return db.collection("users")
                .document(auth.currentUser!!.uid)
                .collection("cities")
                .snapshots().map { snapshot ->
                    snapshot.toObjects(FBCity::class.java)
                }
        }

    fun register(user: FBUser, onComplete: ((Boolean, String?) -> Unit)? = null) {
        val currentUser = auth.currentUser ?: run {
            onComplete?.invoke(false, "Usuário não autenticado")
            return
        }
        val uid = currentUser.uid
        db.collection("users").document(uid).set(user)
            .addOnSuccessListener {
                Log.d("FBDatabase", "Usuário cadastrado no Firestore com sucesso: $uid")
                onComplete?.invoke(true, null)
            }
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao registrar usuário no Firestore: ${e.message}", e)
                onComplete?.invoke(false, e.message)
            }
    }

    fun add(city: FBCity) {
        val currentUser = auth.currentUser ?: return
        if (city.name == null) return
        val uid = currentUser.uid
        db.collection("users").document(uid).collection("cities").document(city.name!!).set(city)
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao adicionar cidade no Firestore: ${e.message}", e)
            }
    }

    fun remove(city: FBCity) {
        val currentUser = auth.currentUser ?: return
        if (city.name == null) return
        val uid = currentUser.uid
        db.collection("users").document(uid).collection("cities").document(city.name!!).delete()
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao remover cidade no Firestore: ${e.message}", e)
            }
    }

    fun update(city: FBCity) {
        if (auth.currentUser == null) throw RuntimeException("Not logged in!")
        val uid = auth.currentUser!!.uid
        val changes = mapOf("lat" to city.lat,"lng" to city.lng,
            "monitored" to city.monitored )
        db.collection("users").document(uid)
            .collection("cities").document(city.name!!).update(changes)
    }
}


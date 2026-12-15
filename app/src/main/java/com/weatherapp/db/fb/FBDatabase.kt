package com.weatherapp.db.fb

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore

class FBDatabase {

    interface Listener {
        fun onUserLoaded(user: FBUser)
        fun onUserSignOut()
        fun onCityAdded(city: FBCity)
        fun onCityUpdated(city: FBCity)
        fun onCityRemoved(city: FBCity)
    }

    private val auth = Firebase.auth
    private val db = Firebase.firestore
    private var citiesListReg: ListenerRegistration? = null
    private var listener: Listener? = null

    fun setListener(listener: Listener) {
        this.listener = listener
        startListening()
    }

    init {
        auth.addAuthStateListener { auth ->
            if (auth.currentUser == null) {
                citiesListReg?.remove()
                citiesListReg = null
                listener?.onUserSignOut()
            } else {
                startListening()
            }
        }
    }

    private fun startListening() {
        val currentUser = auth.currentUser ?: return
        val currentListener = listener ?: return

        citiesListReg?.remove()

        val refCurrUser = db.collection("users").document(currentUser.uid)
        refCurrUser.get()
            .addOnSuccessListener { snapshot ->
                val fbUser = snapshot.toObject(FBUser::class.java)
                if (fbUser != null && (!fbUser.name.isNullOrBlank() || !fbUser.email.isNullOrBlank())) {
                    currentListener.onUserLoaded(fbUser)
                } else {
                    val newUser = FBUser().apply {
                        this.name = currentUser.displayName ?: currentUser.email?.substringBefore("@") ?: ""
                        this.email = currentUser.email ?: ""
                    }
                    refCurrUser.set(newUser)
                        .addOnFailureListener { e ->
                            Log.e("FBDatabase", "Erro ao criar perfil do usuário no Firestore: ${e.message}", e)
                        }
                    currentListener.onUserLoaded(newUser)
                }

                citiesListReg = refCurrUser.collection("cities")
                    .addSnapshotListener { snapshots, ex ->
                        if (ex != null) {
                            Log.e("FBDatabase", "Erro ao escutar coleção de cidades: ${ex.message}", ex)
                            return@addSnapshotListener
                        }
                        snapshots?.documentChanges?.forEach { change ->
                            val fbCity = change.document.toObject(FBCity::class.java)
                            when (change.type) {
                                DocumentChange.Type.ADDED -> listener?.onCityAdded(fbCity)
                                DocumentChange.Type.MODIFIED -> listener?.onCityUpdated(fbCity)
                                DocumentChange.Type.REMOVED -> listener?.onCityRemoved(fbCity)
                            }
                        }
                    }
            }
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao carregar dados do usuário no Firestore: ${e.message}", e)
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


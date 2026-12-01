package com.example.athena

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.api.SessionManager
import com.example.athena.data.models.AchievementItemDto
import com.example.athena.data.models.QbChangePasswordRequest
import com.example.athena.data.models.StudentProfileDto
import com.example.athena.data.models.UpdateProfileRequest
import com.example.athena.util.FirebaseGoogleAuthHelper
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentPerfil : Fragment() {

    private var currentProfile: StudentProfileDto? = null
    private var isLoadingProfile = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_perfil, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val sessionManager = SessionManager.getInstance(requireContext())
        sessionManager.getUser()?.let { localUser ->
            bindHeaderFields(
                view = view,
                name = localUser.full_name,
                email = localUser.email,
                grade = localUser.grade,
                targetScore = localUser.target_icfes_score,
                streakDays = localUser.streak_days
            )
        }

        view.findViewById<View>(R.id.layoutConfiguracion)?.setOnClickListener {
            showEditProfileDialog()
        }

        view.findViewById<View>(R.id.layoutCambiarPassword)?.setOnClickListener {
            showChangePasswordDialog()
        }

        view.findViewById<View>(R.id.layoutNotificaciones)?.setOnClickListener {
            (activity as? MainActivity)?.selectFragment(FragmentNotificaciones())
        }

        view.findViewById<View>(R.id.layoutRanking)?.setOnClickListener {
            (activity as? MainActivity)?.selectFragment(FragmentRanking())
        }

        view.findViewById<View>(R.id.layoutEstadisticas)?.setOnClickListener {
            (activity as? MainActivity)?.selectFragment(FragmentEstadisticas())
        }

        view.findViewById<View>(R.id.layoutCerrarSesion)?.setOnClickListener {
            confirmLogout(sessionManager)
        }

        loadProfileAndAchievements(view)
    }

    override fun onResume() {
        super.onResume()
        view?.let { loadProfileAndAchievements(it) }
    }

    private fun loadProfileAndAchievements(rootView: View) {
        if (isLoadingProfile) return
        isLoadingProfile = true

        val sessionManager = SessionManager.getInstance(requireContext())
        val tvUnreadBadge = rootView.findViewById<TextView>(R.id.tvProfileUnreadBadge)
        val tvAchSummary = rootView.findViewById<TextView>(R.id.tvAchievementsSummaryBadge)
        val containerAch = rootView.findViewById<LinearLayout>(R.id.containerAchievements)

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val profileDef = async { qbApi.getProfile() }
                val achievementsDef = async { qbApi.getAchievements() }
                val unreadDef = async { qbApi.getUnreadNotificationsCount() }

                val profileRes = profileDef.await()
                val achRes = achievementsDef.await()
                val unreadRes = unreadDef.await()

                withContext(Dispatchers.Main) {
                    isLoadingProfile = false
                    if (!isAdded || view == null) return@withContext

                    if (profileRes.isSuccessful && profileRes.body()?.isOk == true && profileRes.body()?.data != null) {
                        val prof = profileRes.body()!!.data!!
                        currentProfile = prof
                        sessionManager.saveUser(prof.toUserDto())
                        bindHeaderFields(
                            view = rootView,
                            name = prof.full_name ?: "Estudiante ATHENA",
                            email = prof.email ?: "",
                            grade = prof.grade,
                            targetScore = prof.target_icfes_score,
                            streakDays = prof.streak_days
                        )
                    }

                    if (unreadRes.isSuccessful && unreadRes.body()?.isOk == true) {
                        val unread = unreadRes.body()?.count ?: unreadRes.body()?.unread_count ?: 0
                        if (unread > 0) {
                            tvUnreadBadge?.text = unread.toString()
                            tvUnreadBadge?.visibility = View.VISIBLE
                        } else {
                            tvUnreadBadge?.visibility = View.GONE
                        }
                    }

                    if (achRes.isSuccessful && achRes.body()?.isOk == true && achRes.body()?.data != null) {
                        val achData = achRes.body()!!.data!!
                        val unlocked = achData.summary?.unlocked_count
                            ?: achData.achievements.count { it.unlocked }
                        val total = achData.summary?.total_count ?: achData.achievements.size
                        tvAchSummary?.text = "$unlocked / $total desbloqueados"
                        renderAchievements(containerAch, achData.achievements)
                    } else {
                        tvAchSummary?.text = "Sin conexión"
                        renderEmptyAchievements(
                            containerAch,
                            "No fue posible cargar tus logros desde Question Bank (:8001)."
                        )
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    isLoadingProfile = false
                    if (!isAdded || view == null) return@withContext
                    tvAchSummary?.text = "Sin conexión"
                    renderEmptyAchievements(containerAch, netErr)
                }
            }
        }
    }

    private fun bindHeaderFields(
        view: View,
        name: String,
        email: String,
        grade: String?,
        targetScore: Int?,
        streakDays: Int?
    ) {
        val tvInitials = view.findViewById<TextView>(R.id.tvAvatarInitials)
        val tvName = view.findViewById<TextView>(R.id.tvUserName)
        val tvEmail = view.findViewById<TextView>(R.id.tvUserEmail)
        val tvMeta = view.findViewById<TextView>(R.id.tvProfileMetaBadge)

        val initials = name.trim().split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "👤" }

        tvInitials?.text = initials
        tvName?.text = name
        tvEmail?.text = email

        val gradeLabel = grade?.takeIf { it.isNotBlank() } ?: "Grado 11°"
        val goalLabel = if (targetScore != null && targetScore > 0) "Meta: $targetScore pts" else "Sin meta definida"
        val streakLabel = "🔥 ${streakDays ?: 0}d"
        tvMeta?.text = "$gradeLabel • $goalLabel • $streakLabel"
    }

    private fun renderAchievements(container: LinearLayout?, list: List<AchievementItemDto>) {
        container ?: return
        container.removeAllViews()
        if (list.isEmpty()) {
            renderEmptyAchievements(container, "Aún no hay logros registrados.")
            return
        }

        val density = resources.displayMetrics.density
        list.forEach { ach ->
            val card = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * density).toInt() }
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card_dark)
                val pad = (14 * density).toInt()
                setPadding(pad, pad, pad, pad)
                alpha = if (ach.unlocked) 1.0f else 0.8f
            }

            val topRow = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.HORIZONTAL
            }

            val badgeEmoji = if (ach.unlocked) "🏅" else "🔒"
            val titleTv = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = "$badgeEmoji ${ach.title}"
                setTextColor(if (ach.unlocked) Color.parseColor("#34D399") else Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
            }

            val stateTv = TextView(requireContext()).apply {
                text = if (ach.unlocked) "Desbloqueado" else "${ach.progress_percent}%"
                setTextColor(
                    if (ach.unlocked) Color.parseColor("#34D399") else Color.parseColor("#60A5FA")
                )
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
            }

            topRow.addView(titleTv)
            topRow.addView(stateTv)

            val descTv = TextView(requireContext()).apply {
                text = ach.description
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, (4 * density).toInt(), 0, (6 * density).toInt())
            }

            val bar = ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (5 * density).toInt()
                )
                max = 100
                progress = ach.progress_percent.coerceIn(0, 100)
            }

            val footTv = TextView(requireContext()).apply {
                text = "Avance: ${ach.current} / ${ach.target} ${ach.unit ?: ""}".trim()
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 11f
                setPadding(0, (4 * density).toInt(), 0, 0)
            }

            card.addView(topRow)
            card.addView(descTv)
            card.addView(bar)
            card.addView(footTv)
            container.addView(card)
        }
    }

    private fun renderEmptyAchievements(container: LinearLayout?, message: String) {
        container ?: return
        container.removeAllViews()
        val density = resources.displayMetrics.density
        val tv = TextView(requireContext()).apply {
            setBackgroundResource(R.drawable.bg_card_dark)
            val pad = (14 * density).toInt()
            setPadding(pad, pad, pad, pad)
            text = message
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        container.addView(tv)
    }

    private fun showEditProfileDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_profile, null)
        val etName = dialogView.findViewById<TextInputEditText>(R.id.etName)
        val etPhone = dialogView.findViewById<TextInputEditText>(R.id.etPhone)
        val etGrade = dialogView.findViewById<TextInputEditText>(R.id.etSchool)
        val etGoal = dialogView.findViewById<TextInputEditText>(R.id.etGoal)
        val etEmail = dialogView.findViewById<TextInputEditText>(R.id.etEmail)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancel)
        val btnSave = dialogView.findViewById<Button>(R.id.btnSave)

        val localUser = SessionManager.getInstance(requireContext()).getUser()
        val prof = currentProfile

        etName.setText(prof?.full_name ?: localUser?.full_name ?: "")
        val currentPhone = prof?.phone?.takeIf { it != "No registrado" } ?: localUser?.phone ?: ""
        etPhone.setText(currentPhone)
        etGrade.setText(prof?.grade ?: localUser?.grade ?: "Grado 11°")
        val scoreVal = prof?.target_icfes_score ?: localUser?.target_icfes_score
        if (scoreVal != null && scoreVal > 0) {
            etGoal.setText(scoreVal.toString())
        }
        etEmail.setText(prof?.email ?: localUser?.email ?: "")
        etEmail.isEnabled = false

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val name = etName.text?.toString()?.trim() ?: ""
            val phone = etPhone.text?.toString()?.trim() ?: ""
            val grade = etGrade.text?.toString()?.trim() ?: ""
            val goalStr = etGoal.text?.toString()?.trim() ?: ""
            val goalInt = goalStr.toIntOrNull()

            if (name.isEmpty()) {
                Toast.makeText(requireContext(), "El nombre completo es obligatorio.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (goalStr.isNotEmpty() && (goalInt == null || goalInt !in 0..500)) {
                Toast.makeText(
                    requireContext(),
                    "La meta ICFES debe ser un número entre 0 y 500.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false
            btnSave.text = getString(R.string.loading_message)

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val qbApi = ApiClient.getQuestionBankService(requireContext())
                    val response = qbApi.updateProfile(
                        UpdateProfileRequest(
                            full_name = name,
                            phone = phone.ifEmpty { null },
                            grade = grade.ifEmpty { null },
                            target_icfes_score = goalInt
                        )
                    )

                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        btnSave.isEnabled = true
                        btnSave.text = "Guardar cambios"

                        if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                            val updated = response.body()!!.data!!
                            currentProfile = updated
                            SessionManager.getInstance(requireContext()).saveUser(updated.toUserDto())
                            view?.let { root ->
                                bindHeaderFields(
                                    view = root,
                                    name = updated.full_name ?: name,
                                    email = updated.email ?: "",
                                    grade = updated.grade,
                                    targetScore = updated.target_icfes_score,
                                    streakDays = updated.streak_days
                                )
                            }
                            Toast.makeText(
                                requireContext(),
                                "Perfil actualizado exitosamente.",
                                Toast.LENGTH_SHORT
                            ).show()
                            dialog.dismiss()
                        } else {
                            val errMsg = ApiErrorParser.parseHttpError(
                                response,
                                "No se pudo actualizar el perfil."
                            )
                            Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        btnSave.isEnabled = true
                        btnSave.text = "Guardar cambios"
                        Toast.makeText(requireContext(), netErr, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun showChangePasswordDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_change_password, null)
        val etCurrent = dialogView.findViewById<TextInputEditText>(R.id.etCurrentPassword)
        val etNew = dialogView.findViewById<TextInputEditText>(R.id.etNewProfilePassword)
        val etConfirm = dialogView.findViewById<TextInputEditText>(R.id.etConfirmProfilePassword)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancelPwd)
        val btnSave = dialogView.findViewById<Button>(R.id.btnSavePwd)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val currentPwd = etCurrent.text?.toString() ?: ""
            val newPwd = etNew.text?.toString() ?: ""
            val confirmPwd = etConfirm.text?.toString() ?: ""

            if (currentPwd.isEmpty() || newPwd.isEmpty() || confirmPwd.isEmpty()) {
                Toast.makeText(requireContext(), R.string.error_empty_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newPwd.length < 8) {
                Toast.makeText(
                    requireContext(),
                    "La nueva contraseña debe tener al menos 8 caracteres.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            if (newPwd != confirmPwd) {
                Toast.makeText(requireContext(), R.string.error_password_match, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false
            btnSave.text = getString(R.string.loading_message)

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val qbApi = ApiClient.getQuestionBankService(requireContext())
                    val response = qbApi.changePassword(
                        QbChangePasswordRequest(
                            current_password = currentPwd,
                            new_password = newPwd
                        )
                    )

                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        btnSave.isEnabled = true
                        btnSave.text = "Actualizar clave"

                        if (response.isSuccessful && response.body()?.isOk == true) {
                            Toast.makeText(
                                requireContext(),
                                response.body()?.message ?: "Contraseña cambiada exitosamente.",
                                Toast.LENGTH_LONG
                            ).show()
                            dialog.dismiss()
                        } else {
                            val errMsg = ApiErrorParser.parseHttpError(
                                response,
                                "No se pudo actualizar la contraseña."
                            )
                            Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        btnSave.isEnabled = true
                        btnSave.text = "Actualizar clave"
                        Toast.makeText(requireContext(), netErr, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun confirmLogout(sessionManager: SessionManager) {
        AlertDialog.Builder(requireContext())
            .setTitle("Cerrar sesión")
            .setMessage("¿Deseas cerrar tu sesión actual en ATHENA?")
            .setPositiveButton("Cerrar sesión") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        ApiClient.getCoreService(requireContext()).logout()
                    } catch (_: Exception) {
                    }
                    FirebaseGoogleAuthHelper.signOut(requireContext())
                    sessionManager.clearSession()
                    ApiClient.reset()
                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        requireActivity().finish()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}

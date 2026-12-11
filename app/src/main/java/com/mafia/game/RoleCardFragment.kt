package com.mafia.game

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.mafia.game.databinding.FragmentRoleCardBinding
import com.mafia.game.game.MafiaGameLogic

class RoleCardFragment : Fragment() {

    private var _binding: FragmentRoleCardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRoleCardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val role = arguments?.getString(ARG_ROLE).orEmpty().ifBlank { "CITIZEN" }
        val isAlive = arguments?.getBoolean(ARG_IS_ALIVE, true) ?: true

        binding.tvRoleTitle.text = MafiaGameLogic.roleTitle(role)
        binding.tvRoleDescription.text = MafiaGameLogic.roleDescription(role)
        binding.ivRoleCardIcon.setImageResource(MafiaGameLogic.roleDrawableRes(role))

        if (isAlive) {
            binding.tvRoleAliveBadge.text = "В игре"
            binding.tvRoleAliveBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.success_green))
        } else {
            binding.tvRoleAliveBadge.text = "Выбыл"
            binding.tvRoleAliveBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.muted_text))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_ROLE = "arg_role"
        private const val ARG_IS_ALIVE = "arg_is_alive"

        fun newInstance(role: String, isAlive: Boolean): RoleCardFragment {
            return RoleCardFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_ROLE, role)
                    putBoolean(ARG_IS_ALIVE, isAlive)
                }
            }
        }
    }
}

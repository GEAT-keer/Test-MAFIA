package com.mafia.game

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.mafia.game.databinding.FragmentPhaseActionBinding

data class TargetPlayerItem(
    val uid: String,
    val name: String
)

class PhaseActionFragment : Fragment() {

    private var _binding: FragmentPhaseActionBinding? = null
    private val binding get() = _binding!!

    private var selectedIndex = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPhaseActionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val title = arguments?.getString(ARG_TITLE).orEmpty()
        val prompt = arguments?.getString(ARG_PROMPT).orEmpty()
        val buttonText = arguments?.getString(ARG_BUTTON_TEXT).orEmpty().ifBlank { "ПОДТВЕРДИТЬ" }
        val names = arguments?.getStringArrayList(ARG_TARGET_NAMES) ?: arrayListOf("Пропустить ход")
        val uids = arguments?.getStringArrayList(ARG_TARGET_UIDS) ?: arrayListOf("")

        binding.tvPhaseTitle.text = title
        binding.tvPhasePrompt.text = prompt
        binding.btnConfirmPhase.text = buttonText

        if (title == "Наблюдение") {
            binding.btnExitRoomEliminated.visibility = View.VISIBLE
            binding.btnExitRoomEliminated.setOnClickListener {
                val result = Bundle().apply {
                    putString(BUNDLE_TARGET_UID, "EXIT_ROOM")
                    putString(BUNDLE_TARGET_NAME, "Выйти из комнаты")
                }
                setFragmentResult(REQUEST_KEY_PHASE_ACTION, result)
            }
        } else {
            binding.btnExitRoomEliminated.visibility = View.GONE
        }

        val items = names.mapIndexed { idx, name ->
            TargetPlayerItem(
                uid = uids.getOrNull(idx).orEmpty(),
                name = name
            )
        }

        binding.rvTargetPlayers.layoutManager = LinearLayoutManager(requireContext())
        val adapter = TargetPlayersAdapter(items) { position ->
            selectedIndex = position
        }
        binding.rvTargetPlayers.adapter = adapter

        binding.btnConfirmPhase.setOnClickListener {
            val selectedItem = items.getOrNull(selectedIndex) ?: items.first()
            val result = Bundle().apply {
                putString(BUNDLE_TARGET_UID, selectedItem.uid)
                putString(BUNDLE_TARGET_NAME, selectedItem.name)
            }
            setFragmentResult(REQUEST_KEY_PHASE_ACTION, result)
            binding.btnConfirmPhase.isEnabled = false
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class TargetPlayersAdapter(
        private val items: List<TargetPlayerItem>,
        private val onSelected: (Int) -> Unit
    ) : RecyclerView.Adapter<TargetPlayersAdapter.ViewHolder>() {

        private var checkedPosition = 0

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val cardItem: MaterialCardView = view.findViewById(R.id.cardTargetItem)
            val tvName: TextView = view.findViewById(R.id.tvTargetName)
            val tvBadge: TextView = view.findViewById(R.id.tvSelectedBadge)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_target_player, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvName.text = item.name

            val isSelected = (position == checkedPosition)
            if (isSelected) {
                holder.cardItem.strokeColor = 0xFFE5B94C.toInt()
                holder.cardItem.strokeWidth = (2f * holder.itemView.resources.displayMetrics.density).toInt()
                holder.tvBadge.visibility = View.VISIBLE
            } else {
                holder.cardItem.strokeColor = 0xFF2B2F3A.toInt()
                holder.cardItem.strokeWidth = (1f * holder.itemView.resources.displayMetrics.density).toInt()
                holder.tvBadge.visibility = View.GONE
            }

            holder.itemView.setOnClickListener {
                val old = checkedPosition
                checkedPosition = holder.adapterPosition
                notifyItemChanged(old)
                notifyItemChanged(checkedPosition)
                onSelected(checkedPosition)
            }
        }

        override fun getItemCount(): Int = items.size
    }

    companion object {
        const val REQUEST_KEY_PHASE_ACTION = "request_key_phase_action"
        const val BUNDLE_TARGET_UID = "bundle_target_uid"
        const val BUNDLE_TARGET_NAME = "bundle_target_name"

        private const val ARG_TITLE = "arg_title"
        private const val ARG_PROMPT = "arg_prompt"
        private const val ARG_BUTTON_TEXT = "arg_button_text"
        private const val ARG_TARGET_NAMES = "arg_target_names"
        private const val ARG_TARGET_UIDS = "arg_target_uids"

        fun newInstance(
            title: String,
            prompt: String,
            buttonText: String,
            targetNames: List<String>,
            targetUids: List<String>
        ): PhaseActionFragment {
            return PhaseActionFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putString(ARG_PROMPT, prompt)
                    putString(ARG_BUTTON_TEXT, buttonText)
                    putStringArrayList(ARG_TARGET_NAMES, ArrayList(targetNames))
                    putStringArrayList(ARG_TARGET_UIDS, ArrayList(targetUids))
                }
            }
        }
    }
}

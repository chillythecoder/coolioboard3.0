package com.coolioboard.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.coolioboard.app.R
import com.coolioboard.app.databinding.ItemSoundButtonBinding
import com.coolioboard.app.model.Sound

class SoundAdapter(
    private val onPlay: (Sound) -> Unit,
    private val onOptions: (Sound) -> Unit
) : ListAdapter<Sound, SoundAdapter.SoundViewHolder>(DIFF_CALLBACK) {

    private var playingIds: Set<String> = emptySet()

    fun setPlayingIds(ids: Set<String>) {
        val changed = (playingIds - ids) + (ids - playingIds)
        playingIds = ids
        if (changed.isEmpty()) return
        currentList.forEachIndexed { index, sound ->
            if (sound.id in changed) notifyItemChanged(index)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SoundViewHolder {
        val binding = ItemSoundButtonBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SoundViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SoundViewHolder, position: Int) {
        holder.bind(getItem(position), playingIds.contains(getItem(position).id))
    }

    inner class SoundViewHolder(private val binding: ItemSoundButtonBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(sound: Sound, isPlaying: Boolean) {
            val context = binding.root.context
            binding.soundName.text = sound.name
            binding.playingRow.visibility = if (isPlaying) View.VISIBLE else View.INVISIBLE
            binding.soundCard.contentDescription = context.getString(R.string.cd_sound_button, sound.name)

            applyStroke(isPlaying, hasFocus = binding.soundCard.isFocused)

            binding.soundCard.setOnClickListener { onPlay(sound) }
            binding.soundCard.setOnLongClickListener {
                onOptions(sound)
                true
            }
            binding.btnOverflow.setOnClickListener { onOptions(sound) }
            binding.soundCard.setOnFocusChangeListener { _, hasFocus ->
                applyStroke(playingIds.contains(sound.id), hasFocus)
            }
        }

        private fun applyStroke(isPlaying: Boolean, hasFocus: Boolean) {
            val context = binding.root.context
            val colorRes = when {
                isPlaying -> R.color.status_playing
                hasFocus -> R.color.accent_focus_ring
                else -> R.color.outline
            }
            val widthDp = if (isPlaying || hasFocus) 3 else 1
            binding.soundCard.strokeColor = ContextCompat.getColor(context, colorRes)
            binding.soundCard.strokeWidth = context.dp(widthDp)
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Sound>() {
            override fun areItemsTheSame(oldItem: Sound, newItem: Sound) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Sound, newItem: Sound) = oldItem == newItem
        }
    }
}

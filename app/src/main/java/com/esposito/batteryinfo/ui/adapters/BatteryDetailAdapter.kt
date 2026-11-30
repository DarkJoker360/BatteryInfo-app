/*
 * SPDX-FileCopyrightText: 2025 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package com.esposito.batteryinfo.ui.adapters

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat
import com.esposito.batteryinfo.R
import com.google.android.material.color.MaterialColors
import com.esposito.batteryinfo.databinding.ItemBatteryDetailBinding
import com.esposito.batteryinfo.ui.models.BatteryDetailItem
import com.esposito.batteryinfo.ui.models.BatteryDetailValueTone

class BatteryDetailAdapter : ListAdapter<BatteryDetailItem, BatteryDetailAdapter.DetailViewHolder>(BatteryDetailDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DetailViewHolder {
        val binding = ItemBatteryDetailBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return DetailViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DetailViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DetailViewHolder(private val binding: ItemBatteryDetailBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: BatteryDetailItem) {
            binding.imgIcon.setImageResource(item.iconRes)
            binding.txtTitle.text = item.title
            binding.txtValue.text = item.getFormattedValue()
            applyValueTone(item.valueTone)
        }

        private fun applyValueTone(tone: BatteryDetailValueTone) {
            val (backgroundColor, contentColor) = when (tone) {
                BatteryDetailValueTone.DEFAULT -> {
                    binding.txtValue.backgroundTintList = null
                    binding.txtValue.setTextColor(
                        MaterialColors.getColor(
                            binding.txtValue,
                            com.google.android.material.R.attr.colorOnSecondaryContainer
                        )
                    )
                    return
                }
                BatteryDetailValueTone.GOOD -> R.color.status_good_container to R.color.status_good_content
                BatteryDetailValueTone.CAUTION -> R.color.status_caution_container to R.color.status_caution_content
                BatteryDetailValueTone.ERROR -> R.color.status_error_container to R.color.status_error_content
            }
            binding.txtValue.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(binding.root.context, backgroundColor)
            )
            binding.txtValue.setTextColor(
                ContextCompat.getColor(binding.root.context, contentColor)
            )
        }
    }

    private class BatteryDetailDiffCallback : DiffUtil.ItemCallback<BatteryDetailItem>() {
        override fun areItemsTheSame(oldItem: BatteryDetailItem, newItem: BatteryDetailItem): Boolean {
            return oldItem.title == newItem.title
        }

        override fun areContentsTheSame(oldItem: BatteryDetailItem, newItem: BatteryDetailItem): Boolean {
            return oldItem == newItem
        }
    }
}
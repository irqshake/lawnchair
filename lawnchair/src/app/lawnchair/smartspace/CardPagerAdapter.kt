/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.smartspace

import android.content.Context
import android.util.SparseArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.viewpager.widget.PagerAdapter
import app.lawnchair.smartspace.model.SmartspaceTarget
import com.android.launcher3.R
import com.android.launcher3.util.Themes

class CardPagerAdapter(context: Context) : PagerAdapter() {

    private val currentTextColor = Themes.getAttrColor(context, R.attr.workspaceTextColor)
    private val targets = mutableListOf<SmartspaceTarget>()
    private var smartspaceTargets = targets
    private val holders = SparseArray<ViewHolder>()

    override fun hasStableIds() = true

    override fun getItemId(position: Int): Long =
        smartspaceTargets.getOrNull(position)?.id?.hashCode()?.toLong() ?: NO_ITEM_ID

    fun setTargets(newTargets: List<SmartspaceTarget>) {
        if (newTargets == targets) return
        targets.clear()
        targets.addAll(newTargets)
        notifyDataSetChanged()
    }

    override fun instantiateItem(container: ViewGroup, position: Int): ViewHolder {
        val target = smartspaceTargets[position]
        val card = createBaseCard(container, getFeatureType(target))
        val viewHolder = ViewHolder(position, card, target)
        onBindViewHolder(viewHolder)
        container.addView(card)
        holders.put(position, viewHolder)
        return viewHolder
    }

    override fun destroyItem(container: ViewGroup, position: Int, obj: Any) {
        val viewHolder = obj as? ViewHolder ?: return
        container.removeView(viewHolder.card)
        if (holders[position] == viewHolder) {
            holders.remove(position)
        }
    }

    fun getCardAtPosition(position: Int) = holders[position]?.card

    override fun getItemPosition(obj: Any): Int {
        val viewHolder = obj as? ViewHolder ?: return POSITION_NONE
        val target = getTargetAtPosition(viewHolder.position)
        if (viewHolder.target === target) {
            return POSITION_UNCHANGED
        }
        if (target == null ||
            getFeatureType(target) !== getFeatureType(viewHolder.target) ||
            target.id != viewHolder.target.id
        ) {
            return POSITION_NONE
        }
        viewHolder.target = target
        onBindViewHolder(viewHolder)
        return POSITION_UNCHANGED
    }

    private fun getTargetAtPosition(position: Int): SmartspaceTarget? {
        if (position !in 0 until smartspaceTargets.size) {
            return null
        }
        return smartspaceTargets[position]
    }

    private fun onBindViewHolder(viewHolder: ViewHolder) {
        val target = smartspaceTargets[viewHolder.position]
        val card = viewHolder.card
        card.setSmartspaceTarget(target, smartspaceTargets.size > 1)
        card.setPrimaryTextColor(currentTextColor)
    }

    override fun getCount() = smartspaceTargets.size

    override fun isViewFromObject(view: View, obj: Any): Boolean {
        return view === (obj as? ViewHolder)?.card
    }

    private fun createBaseCard(
        container: ViewGroup,
        featureType: SmartspaceTarget.FeatureType,
    ): BcSmartspaceCard {
        val layout = when (featureType) {
            SmartspaceTarget.FeatureType.FEATURE_WEATHER -> R.layout.smartspace_card_date
            else -> R.layout.smartspace_card
        }
        return LayoutInflater.from(container.context)
            .inflate(layout, container, false) as BcSmartspaceCard
    }

    private fun getFeatureType(target: SmartspaceTarget) = target.featureType

    class ViewHolder internal constructor(
        val position: Int,
        val card: BcSmartspaceCard,
        var target: SmartspaceTarget,
    )

    private companion object {
        const val NO_ITEM_ID = -1L
    }
}

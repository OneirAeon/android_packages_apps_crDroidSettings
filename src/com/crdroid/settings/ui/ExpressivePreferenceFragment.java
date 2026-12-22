/*
 * Copyright (C) 2026 OneirAeon
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.crdroid.settings.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import com.android.settings.R;
import com.android.settings.SettingsActivity;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.spa.preference.ComposePreference;
import com.android.settings.widget.HighlightablePreferenceGroupAdapter;
import com.android.settingslib.widget.DrawableStateLayout;
import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.IllustrationPreference;
import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsThemeHelper;
import com.android.settingslib.widget.TopIntroPreference;

/**
 * Material 3 Expressive base fragment for crDroidSettings pages.
 * Delegates segmented card rendering to SettingsLib's native
 * {@link com.android.settingslib.widget.SettingsPreferenceGroupAdapter} (via
 * {@link HighlightablePreferenceGroupAdapter}) while adding pastel tonal
 * circular icon badges and optional per-category reset.
 */
public abstract class ExpressivePreferenceFragment extends SettingsPreferenceFragment {

    private static final int MENU_RESET_CATEGORY = Menu.FIRST + 77;
    private static final String SAVE_HIGHLIGHTED_KEY = "android:preference_highlighted";

    private boolean mHighlightRestored;

    /** Override and return true to display a category reset button in the toolbar. */
    protected boolean supportsCategoryReset() {
        return false;
    }

    /** Override alongside {@link #supportsCategoryReset()} to reset this category's settings. */
    protected void onResetCategory(@NonNull Context context) {
        // Default no-op
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        if (icicle != null) {
            mHighlightRestored = icicle.getBoolean(SAVE_HIGHLIGHTED_KEY);
        }
    }

    @Override
    protected RecyclerView.Adapter onCreateAdapter(PreferenceScreen preferenceScreen) {
        final Bundle arguments = getArguments();
        mAdapter = new ExpressivePreferenceGroupAdapter(
                preferenceScreen,
                arguments == null ? null : arguments.getString(SettingsActivity.EXTRA_FRAGMENT_ARG_KEY),
                mHighlightRestored);
        return mAdapter;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RecyclerView list = getListView();
        if (list != null) {
            ExpressivePalette.applyBottomNavInsetPadding(list, 0f, 6f, 0f, 20f);
        }
        applyExpressiveIconBadges();
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        if (supportsCategoryReset()) {
            menu.add(0, MENU_RESET_CATEGORY, 0, R.string.reset_settings_title)
                    .setIcon(R.drawable.ic_reset)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (supportsCategoryReset() && item.getItemId() == MENU_RESET_CATEGORY) {
            showCategoryResetDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showCategoryResetDialog() {
        Context ctx = getContext();
        if (ctx == null) return;
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.cr_revamp_reset_category_title)
                .setMessage(R.string.cr_revamp_reset_category_message)
                .setPositiveButton(R.string.ok, (dialog, which) -> {
                    Context appCtx = ctx.getApplicationContext();
                    onResetCategory(appCtx);
                    if (isAdded() && getActivity() != null) {
                        getActivity().recreate();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Wraps preference icons in adaptive Light/Dark pastel circular tonal badges. */
    protected void applyExpressiveIconBadges() {
        if (getContext() == null || getPreferenceScreen() == null) return;
        int[] counter = {0};
        applyBadgesToGroup(getPreferenceScreen(), requireContext(), counter);
    }

    private void applyBadgesToGroup(PreferenceGroup group, Context ctx, int[] counter) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference pref = group.getPreference(i);
            if (pref instanceof PreferenceGroup) {
                applyBadgesToGroup((PreferenceGroup) pref, ctx, counter);
            } else if (isCardItem(pref)) {
                Drawable icon = pref.getIcon();
                if (icon instanceof TonalIconBadgeDrawable
                        || icon instanceof TonalPlaceholderBadgeDrawable) {
                    continue;
                }
                ExpressivePalette.BadgeTone tone =
                        ExpressivePalette.toneForIndex(counter[0]++);
                int container = ExpressivePalette.badgeContainer(ctx, tone);
                int content = ExpressivePalette.badgeContent(ctx, tone);
                if (icon != null) {
                    pref.setIcon(new TonalIconBadgeDrawable(ctx, icon, container, content));
                } else {
                    pref.setIcon(new TonalPlaceholderBadgeDrawable(ctx, container, content));
                }
            }
        }
    }

    static boolean isCardItem(@Nullable Preference pref) {
        return pref != null
                && !(pref instanceof PreferenceCategory)
                && !(pref instanceof FooterPreference)
                && !(pref instanceof ComposePreference)
                && !(pref instanceof IllustrationPreference)
                && !(pref instanceof MainSwitchPreference)
                && !(pref instanceof TopIntroPreference);
    }

    private static boolean isExcludedFromCard(@Nullable Preference pref) {
        return pref instanceof ComposePreference
                || pref instanceof MainSwitchPreference
                || pref instanceof IllustrationPreference;
    }

    /**
     * Circular pastel tonal badge wrapping a preference vector icon, matching the M3 Expressive
     * icon language in both Light and Dark themes.
     */
    public static final class TonalIconBadgeDrawable extends Drawable {
        private final Drawable mInner;
        private final Paint mCirclePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int mSizePx;
        private final int mIconInsetPx;

        public TonalIconBadgeDrawable(@NonNull Context ctx, @NonNull Drawable icon,
                @ColorInt int containerColor, @ColorInt int contentColor) {
            float density = ctx.getResources().getDisplayMetrics().density;
            mSizePx = Math.round(38f * density);
            mIconInsetPx = Math.round(9f * density);
            mCirclePaint.setStyle(Paint.Style.FILL);
            mCirclePaint.setColor(containerColor);
            mInner = icon.mutate();
            mInner.setTint(contentColor);
        }

        @Override
        public int getIntrinsicWidth() {
            return mSizePx;
        }

        @Override
        public int getIntrinsicHeight() {
            return mSizePx;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float r = Math.min(b.width(), b.height()) / 2f;
            canvas.drawCircle(cx, cy, r, mCirclePaint);
            mInner.setBounds(
                    b.left + mIconInsetPx,
                    b.top + mIconInsetPx,
                    b.right - mIconInsetPx,
                    b.bottom - mIconInsetPx);
            mInner.draw(canvas);
        }

        @Override
        public void setAlpha(int alpha) {
            mCirclePaint.setAlpha(alpha);
            mInner.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mInner.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * Subtle tonal circular placeholder badge for preferences that omit android:icon,
     * keeping leading icon alignment consistent across sibling segmented cards.
     */
    public static final class TonalPlaceholderBadgeDrawable extends Drawable {
        private final Paint mCirclePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int mSizePx;
        private final float mDotRadiusPx;
        private final int mBaseDotAlpha = 215;

        public TonalPlaceholderBadgeDrawable(@NonNull Context ctx,
                @ColorInt int containerColor, @ColorInt int contentColor) {
            float density = ctx.getResources().getDisplayMetrics().density;
            mSizePx = Math.round(38f * density);
            mDotRadiusPx = 4.5f * density;
            mCirclePaint.setStyle(Paint.Style.FILL);
            mCirclePaint.setColor(containerColor);
            mDotPaint.setStyle(Paint.Style.FILL);
            mDotPaint.setColor(ColorUtils.setAlphaComponent(contentColor, mBaseDotAlpha));
        }

        @Override
        public int getIntrinsicWidth() {
            return mSizePx;
        }

        @Override
        public int getIntrinsicHeight() {
            return mSizePx;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float r = Math.min(b.width(), b.height()) / 2f;
            canvas.drawCircle(cx, cy, r, mCirclePaint);
            canvas.drawCircle(cx, cy, mDotRadiusPx, mDotPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            mCirclePaint.setAlpha(alpha);
            mDotPaint.setAlpha(Math.round(alpha * (mBaseDotAlpha / 255f)));
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mDotPaint.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * Bridges crDroidSettings' self-styled header/switch preferences
     * ({@link ComposePreference}, {@link MainSwitchPreference},
     * {@link IllustrationPreference}) with SettingsLib's native
     * {@link com.android.settingslib.widget.SettingsPreferenceGroupAdapter},
     * since those three classes do not yet implement
     * {@link com.android.settingslib.widget.GroupSectionDividerMixin}.
     */
    private static final class ExpressivePreferenceGroupAdapter
            extends HighlightablePreferenceGroupAdapter {

        ExpressivePreferenceGroupAdapter(PreferenceGroup preferenceGroup, @Nullable String key,
                boolean highlightRequested) {
            super(preferenceGroup, key, highlightRequested);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position) {
            super.onBindViewHolder(holder, position);
            final View v = holder.itemView;
            final Context context = v.getContext();
            if (context == null || !SettingsThemeHelper.isExpressiveTheme(context)) {
                return;
            }
            final int count = getItemCount();
            if (position < 0 || position >= count) {
                return;
            }
            final Preference item = getItem(position);
            if (isExcludedFromCard(item)) {
                v.setBackground(null);
                v.setClipToOutline(false);
                v.setPaddingRelative(0, v.getPaddingTop(), 0, v.getPaddingBottom());
                return;
            }
            if (!isCardItem(item)) {
                return;
            }
            final boolean prevExcluded = position > 0 && isExcludedFromCard(getItem(position - 1));
            final boolean nextExcluded =
                    position + 1 < count && isExcludedFromCard(getItem(position + 1));
            if (!prevExcluded && !nextExcluded) {
                return;
            }
            if (v instanceof DrawableStateLayout) {
                final DrawableStateLayout dsl = (DrawableStateLayout) v;
                final int[] state = dsl.getExtraDrawableState();
                if (state != null) {
                    final int[] updated = state.clone();
                    for (int i = 0; i < updated.length; i++) {
                        updated[i] = promotePositionState(updated[i], prevExcluded, nextExcluded);
                    }
                    dsl.setExtraDrawableState(updated);
                }
            } else {
                final int nextState = promotePositionState(
                        resolveFallbackState(position, count, item), prevExcluded, nextExcluded);
                final boolean highlighted = Boolean.TRUE.equals(v.getTag(R.id.preference_highlighted));
                final int bgRes = roundCornerDrawableForState(nextState, highlighted);
                if (bgRes != 0) {
                    v.setClipToOutline(true);
                    v.setBackgroundResource(bgRes);
                }
            }
        }

        private int resolveFallbackState(int position, int count, Preference item) {
            final Preference prev = position > 0 ? getItem(position - 1) : null;
            final Preference next = position + 1 < count ? getItem(position + 1) : null;
            final boolean hasPrev = prev != null
                    && isCardItem(prev)
                    && prev.getParent() == item.getParent();
            final boolean hasNext = next != null
                    && isCardItem(next)
                    && next.getParent() == item.getParent();
            if (hasPrev && hasNext) {
                return android.R.attr.state_middle;
            }
            if (hasPrev) {
                return android.R.attr.state_last;
            }
            if (hasNext) {
                return android.R.attr.state_first;
            }
            return android.R.attr.state_single;
        }

        private static int promotePositionState(int attr, boolean prevExcluded,
                boolean nextExcluded) {
            if (prevExcluded && nextExcluded) {
                if (attr == android.R.attr.state_first
                        || attr == android.R.attr.state_middle
                        || attr == android.R.attr.state_last) {
                    return android.R.attr.state_single;
                }
            } else if (prevExcluded) {
                if (attr == android.R.attr.state_middle) {
                    return android.R.attr.state_first;
                }
                if (attr == android.R.attr.state_last) {
                    return android.R.attr.state_single;
                }
            } else if (nextExcluded) {
                if (attr == android.R.attr.state_middle) {
                    return android.R.attr.state_last;
                }
                if (attr == android.R.attr.state_first) {
                    return android.R.attr.state_single;
                }
            }
            return attr;
        }

        private static int roundCornerDrawableForState(int state, boolean highlighted) {
            if (state == android.R.attr.state_first) {
                return highlighted
                        ? com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_top_highlighted
                        : com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_top;
            }
            if (state == android.R.attr.state_middle) {
                return highlighted
                        ? com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_center_highlighted
                        : com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_center;
            }
            if (state == android.R.attr.state_last) {
                return highlighted
                        ? com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_bottom_highlighted
                        : com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_bottom;
            }
            if (state == android.R.attr.state_single) {
                return highlighted
                        ? com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background_highlighted
                        : com.android.settingslib.widget.theme.R.drawable
                                .settingslib_round_background;
            }
            return 0;
        }
    }
}

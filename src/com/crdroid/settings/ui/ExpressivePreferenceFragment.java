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
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.spa.preference.ComposePreference;
import com.android.settingslib.widget.FooterPreference;

/**
 * Material 3 Expressive base fragment for crDroidSettings pages.
 * Renders contiguous preference groups as adaptive Light/Dark segmented cards
 * with pastel tonal circular icon badges and optional per-category reset.
 */
public abstract class ExpressivePreferenceFragment extends SettingsPreferenceFragment {

    private static final int MENU_RESET_CATEGORY = Menu.FIRST + 77;
    private boolean mDecorationAttached;

    /** Override and return true to display a category reset button in the toolbar. */
    protected boolean supportsCategoryReset() {
        return false;
    }

    /** Override alongside {@link #supportsCategoryReset()} to reset this category's settings. */
    protected void onResetCategory(@NonNull Context context) {
        // Default no-op
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Context ctx = requireContext();
        view.setBackgroundColor(ExpressivePalette.pageBackground(ctx));
        setDivider(null);
        RecyclerView list = getListView();
        if (list != null) {
            float density = ctx.getResources().getDisplayMetrics().density;
            list.setBackgroundColor(ExpressivePalette.pageBackground(ctx));
            list.setPadding(0, Math.round(6f * density), 0, Math.round(28f * density));
            list.setClipToPadding(false);
            if (!mDecorationAttached) {
                list.addItemDecoration(new ExpressiveSegmentedCardDecoration(ctx));
                list.addOnChildAttachStateChangeListener(
                        new ExpressiveTypographyAttachListener(ctx, list));
                mDecorationAttached = true;
            }
        }
        applyExpressiveIconBadges();
    }

    @Override
    public void onDestroyView() {
        mDecorationAttached = false;
        super.onDestroyView();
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
                if (icon != null && !(icon instanceof TonalIconBadgeDrawable)) {
                    ExpressivePalette.BadgeTone tone =
                            ExpressivePalette.toneForIndex(counter[0]++);
                    pref.setIcon(new TonalIconBadgeDrawable(
                            ctx,
                            icon,
                            ExpressivePalette.badgeContainer(ctx, tone),
                            ExpressivePalette.badgeContent(ctx, tone)));
                }
            }
        }
    }

    static boolean isCardItem(@Nullable Preference pref) {
        return pref != null
                && !(pref instanceof PreferenceCategory)
                && !(pref instanceof FooterPreference)
                && !(pref instanceof ComposePreference);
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
            mSizePx = Math.round(34f * density);
            mIconInsetPx = Math.round(8f * density);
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
     * Draws Android 16 Material 3 Expressive segmented preference cards:
     * large 22dp outer group corners, tight 4dp inner corners, 2dp gap between sibling items.
     */
    private static final class ExpressiveSegmentedCardDecoration
            extends RecyclerView.ItemDecoration {

        private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mPath = new Path();
        private final RectF mBounds = new RectF();
        private final float mOuterRadius;
        private final float mInnerRadius;
        private final int mHorizontal;
        private final int mItemGap;
        private final int mGroupTop;
        private final int mGroupBottom;

        ExpressiveSegmentedCardDecoration(Context ctx) {
            float density = ctx.getResources().getDisplayMetrics().density;
            mOuterRadius = 20f * density;
            mInnerRadius = 4f * density;
            mHorizontal = Math.round(16f * density);
            mItemGap = Math.round(2f * density);
            mGroupTop = Math.round(4f * density);
            mGroupBottom = Math.round(10f * density);
            mFill.setStyle(Paint.Style.FILL);
            mFill.setColor(ExpressivePalette.cardSurface(ctx));
        }

        @Nullable
        private static Preference getPreference(RecyclerView parent, int position) {
            RecyclerView.Adapter<?> adapter = parent.getAdapter();
            if (!(adapter instanceof PreferenceGroupAdapter)
                    || position < 0
                    || position >= adapter.getItemCount()) {
                return null;
            }
            return ((PreferenceGroupAdapter) adapter).getItem(position);
        }

        private static boolean sameGroup(@Nullable Preference a, @Nullable Preference b) {
            if (!isCardItem(a) || !isCardItem(b)) return false;
            return a.getParent() == b.getParent();
        }

        @Override
        public void getItemOffsets(@NonNull Rect outRect, @NonNull View view,
                @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            int pos = parent.getChildAdapterPosition(view);
            if (pos == RecyclerView.NO_POSITION) return;
            Preference cur = getPreference(parent, pos);
            if (!isCardItem(cur)) return;

            boolean hasPrev = sameGroup(cur, getPreference(parent, pos - 1));
            boolean hasNext = sameGroup(cur, getPreference(parent, pos + 1));

            outRect.left = mHorizontal;
            outRect.right = mHorizontal;
            outRect.top = hasPrev ? mItemGap : mGroupTop;
            outRect.bottom = hasNext ? 0 : mGroupBottom;
        }

        @Override
        public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent,
                @NonNull RecyclerView.State state) {
            int childCount = parent.getChildCount();
            for (int i = 0; i < childCount; i++) {
                View child = parent.getChildAt(i);
                int pos = parent.getChildAdapterPosition(child);
                if (pos == RecyclerView.NO_POSITION) continue;
                Preference cur = getPreference(parent, pos);
                if (!isCardItem(cur)) continue;

                boolean hasPrev = sameGroup(cur, getPreference(parent, pos - 1));
                boolean hasNext = sameGroup(cur, getPreference(parent, pos + 1));

                float topR = hasPrev ? mInnerRadius : mOuterRadius;
                float botR = hasNext ? mInnerRadius : mOuterRadius;
                float[] radii = {
                        topR, topR,
                        topR, topR,
                        botR, botR,
                        botR, botR
                };

                mBounds.set(
                        child.getLeft(),
                        child.getTop(),
                        child.getRight(),
                        child.getBottom());
                mPath.reset();
                mPath.addRoundRect(mBounds, radii, Path.Direction.CW);
                canvas.drawPath(mPath, mFill);
            }
        }
    }

    /**
     * Harmonizes A14 Preference typography and row density to match M3 Expressive / Routines
     * proportions (~15.5sp titles, ~12.5sp summaries, compact 52dp rows).
     */
    private static final class ExpressiveTypographyAttachListener
            implements RecyclerView.OnChildAttachStateChangeListener {

        private final RecyclerView mList;
        private final int mCardPadH;
        private final int mCardPadV;
        private final int mCardMinHeight;
        private final int mCatPadH;
        private final int mCatPadTop;
        private final int mCatPadBottom;

        ExpressiveTypographyAttachListener(Context ctx, RecyclerView list) {
            mList = list;
            float density = ctx.getResources().getDisplayMetrics().density;
            mCardPadH = Math.round(14f * density);
            mCardPadV = Math.round(11f * density);
            mCardMinHeight = Math.round(52f * density);
            mCatPadH = Math.round(20f * density);
            mCatPadTop = Math.round(12f * density);
            mCatPadBottom = Math.round(4f * density);
        }

        @Override
        public void onChildViewAttachedToWindow(@NonNull View view) {
            int pos = mList.getChildAdapterPosition(view);
            if (pos == RecyclerView.NO_POSITION) return;
            Preference pref = ExpressiveSegmentedCardDecoration.getPreference(mList, pos);
            if (pref == null) return;

            TextView title = view.findViewById(android.R.id.title);
            TextView summary = view.findViewById(android.R.id.summary);

            if (isCardItem(pref)) {
                view.setMinimumHeight(mCardMinHeight);
                view.setPaddingRelative(mCardPadH, mCardPadV, mCardPadH, mCardPadV);
                if (title != null) {
                    title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                }
                if (summary != null) {
                    summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                }
            } else if (pref instanceof PreferenceCategory) {
                view.setMinimumHeight(0);
                view.setPaddingRelative(mCatPadH, mCatPadTop, mCatPadH, mCatPadBottom);
                if (title != null) {
                    title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                }
            }
        }

        @Override
        public void onChildViewDetachedFromWindow(@NonNull View view) {
            // No-op
        }
    }
}

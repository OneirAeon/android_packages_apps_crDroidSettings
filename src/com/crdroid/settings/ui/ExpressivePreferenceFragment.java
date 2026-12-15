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
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewParent;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.spa.preference.ComposePreference;
import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.IllustrationPreference;
import com.android.settingslib.widget.TopIntroPreference;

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
        setDividerHeight(0);
        RecyclerView list = getListView();
        if (list != null) {
            list.setBackgroundColor(ExpressivePalette.pageBackground(ctx));
            ExpressivePalette.applyBottomNavInsetPadding(list, 0f, 6f, 0f, 20f);
            if (!mDecorationAttached) {
                ExpressiveSegmentedCardDecoration decoration =
                        new ExpressiveSegmentedCardDecoration(ctx);
                list.addItemDecoration(decoration);
                list.addOnChildAttachStateChangeListener(
                        new ExpressiveTypographyAttachListener(ctx, list, decoration));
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
                && !(pref instanceof TopIntroPreference);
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
     * Applies Material 3 Expressive segmented preference card spacing and clipped
     * rounded RippleDrawable backgrounds (20dp outer corners, 4dp inner corners, 2dp gap).
     */
    private static final class ExpressiveSegmentedCardDecoration
            extends RecyclerView.ItemDecoration {

        private final Context mContext;
        private final int mHorizontal;
        private final int mItemGap;
        private final int mGroupTop;
        private final int mGroupBottom;
        private final int mCategoryAccentColor;

        ExpressiveSegmentedCardDecoration(Context ctx) {
            mContext = ctx;
            float density = ctx.getResources().getDisplayMetrics().density;
            mHorizontal = Math.round(16f * density);
            mItemGap = Math.round(2f * density);
            mGroupTop = Math.round(4f * density);
            mGroupBottom = Math.round(10f * density);
            mCategoryAccentColor = ExpressivePalette.primaryAccent(ctx);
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

        void applyCardBackground(RecyclerView parent, View child, int pos) {
            Preference cur = getPreference(parent, pos);
            Drawable currentBg = child.getBackground();
            if (!isCardItem(cur)) {
                if (currentBg instanceof ExpressivePalette.ExpressiveCardDrawable) {
                    child.setBackground(null);
                }
                if (cur instanceof PreferenceCategory) {
                    TextView title = child.findViewById(android.R.id.title);
                    if (title != null && title.getCurrentTextColor() != mCategoryAccentColor) {
                        title.setTextColor(mCategoryAccentColor);
                    }
                }
                return;
            }

            boolean hasPrev = sameGroup(cur, getPreference(parent, pos - 1));
            boolean hasNext = sameGroup(cur, getPreference(parent, pos + 1));
            int shapeKey = (hasPrev ? 1 : 0) | (hasNext ? 2 : 0);
            if (!(currentBg instanceof ExpressivePalette.ExpressiveCardDrawable)
                    || ((ExpressivePalette.ExpressiveCardDrawable) currentBg).getShapeKey()
                            != shapeKey) {
                child.setBackground(
                        ExpressivePalette.createSegmentedCardBackground(mContext, hasPrev, hasNext));
            }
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
                applyCardBackground(parent, child, pos);
            }
        }
    }

    /**
     * Applies Balanced M3 Expressive typography and compact single-layer row padding:
     * 16.5sp titles, 13.5sp summaries, 13dp vertical inner padding (no double padding),
     * 56dp minimum card height, and accented SemiBold category headers.
     */
    private static final class ExpressiveTypographyAttachListener
            implements RecyclerView.OnChildAttachStateChangeListener {

        private final RecyclerView mList;
        private final ExpressiveSegmentedCardDecoration mDecoration;
        private final int mCardPadH;
        private final int mCardPadV;
        private final int mCardMinHeight;
        private final int mIconFrameMinWidth;
        private final int mIconFramePadEnd;
        private final int mIconFramePadV;
        private final int mCatPadH;
        private final int mCatPadTop;
        private final int mCatPadBottom;
        private final int mCategoryAccentColor;

        ExpressiveTypographyAttachListener(Context ctx, RecyclerView list,
                ExpressiveSegmentedCardDecoration decoration) {
            mList = list;
            mDecoration = decoration;
            float density = ctx.getResources().getDisplayMetrics().density;
            mCardPadH = Math.round(16f * density);
            mCardPadV = Math.round(13f * density);
            mCardMinHeight = Math.round(56f * density);
            mIconFrameMinWidth = Math.round(50f * density);
            mIconFramePadEnd = Math.round(12f * density);
            mIconFramePadV = Math.round(4f * density);
            mCatPadH = Math.round(20f * density);
            mCatPadTop = Math.round(14f * density);
            mCatPadBottom = Math.round(6f * density);
            mCategoryAccentColor = ExpressivePalette.primaryAccent(ctx);
        }

        @Override
        public void onChildViewAttachedToWindow(@NonNull View view) {
            int pos = mList.getChildAdapterPosition(view);
            if (pos == RecyclerView.NO_POSITION) return;
            Preference pref = ExpressiveSegmentedCardDecoration.getPreference(mList, pos);
            if (pref == null) return;

            mDecoration.applyCardBackground(mList, view, pos);

            TextView title = view.findViewById(android.R.id.title);
            TextView summary = view.findViewById(android.R.id.summary);

            if (isCardItem(pref)) {
                view.setMinimumHeight(mCardMinHeight);
                ViewParent titleParent = title != null ? title.getParent() : null;
                if (titleParent instanceof View && titleParent != view) {
                    view.setPaddingRelative(mCardPadH, 0, mCardPadH, 0);
                    View textContainer = (View) titleParent;
                    textContainer.setPaddingRelative(
                            textContainer.getPaddingStart(),
                            mCardPadV,
                            textContainer.getPaddingEnd(),
                            mCardPadV);
                } else {
                    view.setPaddingRelative(mCardPadH, mCardPadV, mCardPadH, mCardPadV);
                }
                View iconFrame = view.findViewById(android.R.id.icon_frame);
                if (iconFrame == null) {
                    iconFrame = view.findViewById(R.id.icon_frame);
                }
                if (iconFrame != null) {
                    iconFrame.setMinimumWidth(mIconFrameMinWidth);
                    iconFrame.setPaddingRelative(0, mIconFramePadV, mIconFramePadEnd, mIconFramePadV);
                }
                if (title != null) {
                    title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
                }
                if (summary != null) {
                    summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                }
            } else if (pref instanceof PreferenceCategory) {
                view.setMinimumHeight(0);
                view.setPaddingRelative(mCatPadH, mCatPadTop, mCatPadH, mCatPadBottom);
                if (title != null) {
                    title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                    title.setTextColor(mCategoryAccentColor);
                    title.setTypeface(Typeface.create(title.getTypeface(), 600, false));
                }
            }
        }

        @Override
        public void onChildViewDetachedFromWindow(@NonNull View view) {
            // No-op
        }
    }
}

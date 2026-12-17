package org.vassalengine.android;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** Simple left-to-right flow layout that wraps children onto multiple rows. */
public class FlowLayout extends ViewGroup {
    public FlowLayout(Context context) {
        super(context);
    }

    public FlowLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new MarginLayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams p) {
        return new MarginLayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(LayoutParams p) {
        return p instanceof MarginLayoutParams;
    }

    private static MarginLayoutParams lp(View child) {
        LayoutParams p = child.getLayoutParams();
        if (p instanceof MarginLayoutParams) {
            return (MarginLayoutParams) p;
        }
        return new MarginLayoutParams(p);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int maxWidth = widthMode == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : widthSize;
        int availWidth = maxWidth - getPaddingLeft() - getPaddingRight();
        if (availWidth <= 0) availWidth = 1;

        int rowWidth = 0;
        int rowHeight = 0;
        int maxRowWidth = 0;
        int totalHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            MarginLayoutParams p = lp(child);
            int childWSpec = getChildMeasureSpec(widthMeasureSpec,
                getPaddingLeft() + getPaddingRight() + p.leftMargin + p.rightMargin, p.width);
            int childHSpec = getChildMeasureSpec(heightMeasureSpec,
                getPaddingTop() + getPaddingBottom() + p.topMargin + p.bottomMargin, p.height);
            child.measure(childWSpec, childHSpec);
            int cw = child.getMeasuredWidth() + p.leftMargin + p.rightMargin;
            int ch = child.getMeasuredHeight() + p.topMargin + p.bottomMargin;
            if (rowWidth > 0 && rowWidth + cw > availWidth) {
                maxRowWidth = Math.max(maxRowWidth, rowWidth);
                totalHeight += rowHeight;
                rowWidth = 0;
                rowHeight = 0;
            }
            rowWidth += cw;
            rowHeight = Math.max(rowHeight, ch);
        }
        maxRowWidth = Math.max(maxRowWidth, rowWidth);
        totalHeight += rowHeight;

        int measuredWidth = widthMode == MeasureSpec.UNSPECIFIED
            ? maxRowWidth + getPaddingLeft() + getPaddingRight()
            : widthSize;
        int measuredHeight = totalHeight + getPaddingTop() + getPaddingBottom();
        if (heightMeasureSpec != MeasureSpec.UNSPECIFIED) {
            measuredHeight = resolveSize(measuredHeight, heightMeasureSpec);
        }
        setMeasuredDimension(measuredWidth, measuredHeight);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int availWidth = right - left - getPaddingLeft() - getPaddingRight();
        if (availWidth <= 0) availWidth = 1;
        int rowLeft = getPaddingLeft();
        int rowTop = getPaddingTop();
        int rowX = 0;
        int rowHeight = 0;
        int count = getChildCount();
        int index = 0;
        while (index < count) {
            int start = index;
            int width = 0;
            int height = 0;
            int j = index;
            while (j < count) {
                View child = getChildAt(j);
                if (child.getVisibility() == GONE) {
                    j++;
                    continue;
                }
                MarginLayoutParams p = lp(child);
                int cw = child.getMeasuredWidth() + p.leftMargin + p.rightMargin;
                int ch = child.getMeasuredHeight() + p.topMargin + p.bottomMargin;
                if (width > 0 && width + cw > availWidth) {
                    break;
                }
                width += cw;
                height = Math.max(height, ch);
                j++;
            }
            if (j == start) {
                j++;
            }
            int x = rowLeft;
            for (int k = start; k < j; k++) {
                View child = getChildAt(k);
                if (child.getVisibility() == GONE) continue;
                MarginLayoutParams p = lp(child);
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                int cellHeight = ch + p.topMargin + p.bottomMargin;
                int cy = rowTop + p.topMargin + (height - cellHeight) / 2;
                child.layout(x + p.leftMargin, cy, x + p.leftMargin + cw, cy + ch);
                x += cw + p.leftMargin + p.rightMargin;
            }
            rowTop += height;
            index = j;
        }
    }
}

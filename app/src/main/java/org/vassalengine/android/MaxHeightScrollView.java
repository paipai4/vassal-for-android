package org.vassalengine.android;

import android.content.Context;
import android.widget.ScrollView;

/**
 * Vertical ScrollView that wraps its content height but never grows taller than a
 * caller-supplied cap. Used by the module toolbar so an expanded list of tools
 * stays scrollable without squeezing the map off-screen.
 */
public class MaxHeightScrollView extends ScrollView {
    private int maxHeight;

    public MaxHeightScrollView(Context context) {
        super(context);
    }

    public void setMaxHeight(int height) {
        if (maxHeight != height) {
            maxHeight = height;
            requestLayout();
        }
    }

    public int getMaxHeight() {
        return maxHeight;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (maxHeight > 0) {
            int measuredW = getMeasuredWidth();
            int measuredH = getMeasuredHeight();
            if (measuredH > maxHeight) {
                setMeasuredDimension(measuredW, maxHeight);
            }
        }
    }
}

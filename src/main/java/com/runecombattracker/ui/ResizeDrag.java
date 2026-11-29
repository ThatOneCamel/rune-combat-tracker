package com.runecombattracker.ui;

import java.awt.Dimension;

/**
 * Turns RuneLite's dragged overlay size into one scale for the whole meter, so it keeps its
 * proportions instead of stretching. Mouse events and rendering arrive on different threads.
 */
class ResizeDrag
{
	static final int MIN_SCALE = 50;
	static final int MAX_SCALE = 150;

	private boolean pressed;
	/** The meter's size and scale when this drag first resized it. */
	private Dimension startSize;
	private int startScale;
	/** The scale being dragged to, or 0 if this drag has not resized anything. */
	private int scale;

	synchronized void press()
	{
		pressed = true;
		startSize = null;
		scale = 0;
	}

	/** Ends the drag. Returns the scale to save, or 0 if nothing was resized. */
	synchronized int release()
	{
		int result = scale;
		pressed = false;
		startSize = null;
		scale = 0;
		return result;
	}

	/**
	 * @param wanted the size dragged to. The edge not being dragged keeps its starting length.
	 * @param rendered the size last drawn
	 * @param current the scale last drawn, in percent
	 */
	synchronized void resize(Dimension wanted, Dimension rendered, int current)
	{
		// A size seen outside a drag is left over from an earlier one, so ignore it.
		if (!pressed || rendered == null || rendered.width <= 0 || rendered.height <= 0)
		{
			return;
		}
		if (startSize == null)
		{
			startSize = new Dimension(rendered);
			startScale = current;
		}
		double across = (double) wanted.width / startSize.width;
		double down = (double) wanted.height / startSize.height;
		// Follow whichever edge has moved further.
		double factor = Math.abs(across - 1) >= Math.abs(down - 1) ? across : down;
		scale = (int) Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.round(startScale * factor)));
	}

	/** The scale to draw at, given the saved one. */
	synchronized int scaleOr(int saved)
	{
		return scale == 0 ? saved : scale;
	}
}

package com.runecombattracker.ui;

import java.awt.Dimension;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ResizeDragTest
{
	private final ResizeDrag drag = new ResizeDrag();
	private final Dimension start = new Dimension(500, 100);

	@Test
	public void draggingEitherEdgeScalesTheMeter()
	{
		drag.press();
		drag.resize(new Dimension(400, 100), start, 100);
		assertEquals(80, drag.scaleOr(100));
		assertEquals(80, drag.release());

		drag.press();
		drag.resize(new Dimension(500, 70), start, 100);
		assertEquals(70, drag.release());
	}

	@Test
	public void laterEventsMeasureFromWhereTheDragBegan()
	{
		drag.press();
		drag.resize(new Dimension(400, 100), start, 100);
		// By now the meter is drawn smaller, but the untouched edge is still reported at 100.
		drag.resize(new Dimension(350, 100), new Dimension(400, 80), 80);

		assertEquals(70, drag.release());
	}

	@Test
	public void scaleIsClamped()
	{
		drag.press();
		drag.resize(new Dimension(20, 100), start, 100);
		assertEquals(ResizeDrag.MIN_SCALE, drag.scaleOr(100));
		drag.resize(new Dimension(5000, 100), start, 100);
		assertEquals(ResizeDrag.MAX_SCALE, drag.release());
	}

	@Test
	public void sizesOutsideADragAreIgnored()
	{
		drag.resize(new Dimension(250, 100), start, 100);

		assertEquals(90, drag.scaleOr(90));
		assertEquals(0, drag.release());
	}

	@Test
	public void clickWithoutResizingSavesNothing()
	{
		drag.press();

		assertEquals(0, drag.release());
	}
}

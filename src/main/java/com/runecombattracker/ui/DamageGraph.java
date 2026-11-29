package com.runecombattracker.ui;

import com.runecombattracker.tracking.Hit;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.util.Collections;
import java.util.List;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** One player's DPS over the course of a fight, as bars of equal time slices. */
class DamageGraph extends JPanel
{
	private static final long MIN_SLICE_MS = 3000;
	private static final int MAX_BARS = 40;

	private List<Hit> hits = Collections.emptyList();
	private long start;
	private long duration;

	DamageGraph()
	{
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setPreferredSize(new Dimension(0, 70));
	}

	void show(List<Hit> hits, long start, long duration)
	{
		this.hits = hits;
		this.start = start;
		this.duration = duration;
		repaint();
	}

	/** DPS in each slice. The final slice is divided by its full length too. */
	static double[] slices(List<Hit> hits, long start, long duration)
	{
		long slice = sliceLength(duration);
		double[] slices = new double[(int) (duration / slice) + 1];
		for (Hit hit : hits)
		{
			int index = (int) Math.max(0, Math.min(slices.length - 1, (hit.time - start) / slice));
			slices[index] += hit.amount * 1000.0 / slice;
		}
		return slices;
	}

	private static long sliceLength(long duration)
	{
		return Math.max(MIN_SLICE_MS, duration / MAX_BARS + 1);
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		super.paintComponent(g);
		if (hits.isEmpty())
		{
			return;
		}
		double[] slices = slices(hits, start, duration);
		double peak = 0;
		for (double value : slices)
		{
			peak = Math.max(peak, value);
		}

		int top = 16;
		int height = getHeight() - top - 2;
		double barWidth = (double) getWidth() / Math.max(slices.length, 10);
		g.setColor(ColorScheme.BRAND_ORANGE);
		for (int i = 0; i < slices.length; i++)
		{
			int bar = peak <= 0 ? 0 : (int) Math.round(height * slices[i] / peak);
			int x = (int) (i * barWidth);
			g.fillRect(x, top + height - bar, Math.max(1, (int) ((i + 1) * barWidth) - x - 1), bar);
		}

		g.setFont(FontManager.getRunescapeSmallFont());
		g.setColor(Color.WHITE);
		g.drawString("Peak " + Format.dps(peak) + " DPS  ·  " + Math.round(sliceLength(duration) / 1000.0) + "s bars", 4, 12);
	}
}

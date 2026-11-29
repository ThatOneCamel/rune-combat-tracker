package com.runecombattracker.ui;

import com.runecombattracker.Features;
import com.runecombattracker.tracking.DotStats;
import com.runecombattracker.tracking.EncounterStats;
import com.runecombattracker.tracking.Hit;
import com.runecombattracker.tracking.PlayerStats;
import com.runecombattracker.tracking.PrayerUptime;
import com.runecombattracker.tracking.ResourceStats;
import com.runecombattracker.tracking.TargetStats;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** The side panel: pick a fight, then drill into one player. All methods run on the Swing thread. */
public class MeterPanel extends PluginPanel
{
	public interface Actions
	{
		void endFight();

		void clearHistory();

		/** Lists the latest hidden fight. */
		void keepLastFight();

		void copyLogPath();
	}

	private static final int RECENT_HITS = 30;

	private final JComboBox<String> fightPicker = new JComboBox<>();
	private final JLabel emptyLabel = new JLabel();
	private final JButton keepButton;
	private final JPanel content = column();

	private final JLabel fightTime = new JLabel();
	private final JLabel fightDps = new JLabel();
	private final JLabel fightDamage = new JLabel();
	private final JLabel fightMax = new JLabel();

	private final JPanel shieldSection = column();
	private final JLabel shieldDamage = new JLabel();
	private final JPanel dotSection = column();
	private final JLabel dotDamage = new JLabel();
	private final JLabel dotDps = new JLabel();
	private final DefaultTableModel dotSources = model("Target", "Type", "Dmg", "Hits");

	private final JPanel uptimeSection = column();
	private final DefaultTableModel uptimeRows = model("Your attacks", "Prayed", "%");
	private final JPanel resourceSection = column();
	private final JLabel prayerLost = new JLabel();
	private final JLabel prayerRate = new JLabel();
	private final JLabel prayerRestored = new JLabel();
	private final DefaultTableModel ammo = model("Ammunition", "Used");
	private JPanel ammoTable;

	private final DefaultTableModel players = model("Player", "DPS", "Top", "Sw", "%");
	private final JTable playerTable = table(players, 0, 34, 28, 28, 38);

	private final JLabel playerHeading = heading("");
	private final JLabel dps = new JLabel();
	private final JLabel recentDps = new JLabel();
	private final JLabel damage = new JLabel();
	private final JLabel share = new JLabel();
	private final JLabel maxHit = new JLabel();
	private final JLabel maxHitTarget = new JLabel();
	private final JLabel swings = new JLabel();
	private final JLabel zeroHits = new JLabel();
	private final JLabel maxRolls = new JLabel();
	private final JLabel accuracy = new JLabel();
	private final JLabel averageHit = new JLabel();

	private final DamageGraph graph = new DamageGraph();
	private final DefaultTableModel targets = model("Target", "Dmg", "Sw", "Top");
	private final DefaultTableModel hitLog = model("Time", "Target", "Hit");

	private List<EncounterStats> encounters = Collections.emptyList();
	/** Null follows the newest fight. */
	private Long pinnedFight;
	/** Null follows the local player. */
	private String pinnedPlayer;
	private boolean updating;
	/** An update held back while the fight list is open, so it does not shift under the mouse. */
	private Runnable pending;
	/** Keeps an open fight's time moving between updates. */
	private final Timer clock = new Timer(250, e -> showFightTime());

	public MeterPanel(Actions actions)
	{
		setLayout(new BorderLayout(0, 6));
		setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel top = column();
		JPanel buttons = new JPanel(new GridLayout(1, 3, 4, 0));
		buttons.setOpaque(false);
		buttons.add(button("End fight", "Close the current fight now", actions::endFight));
		buttons.add(button("Clear", "Forget the fights listed here. Saved logs are kept.", () ->
		{
			if (confirmClear())
			{
				actions.clearHistory();
			}
		}));
		JButton logs = button("Log path", "Copy the fight log folder's path, to paste into your file browser", () -> { });
		Timer restore = new Timer(1500, e -> logs.setText("Log path"));
		restore.setRepeats(false);
		logs.addActionListener(e ->
		{
			actions.copyLogPath();
			// The button is the only sign that anything happened.
			logs.setText("Copied");
			restore.restart();
		});
		buttons.add(logs);
		stack(top, buttons);
		keepButton = button("Keep last fight", "", actions::keepLastFight);
		keepButton.setVisible(false);
		stack(top, keepButton);
		stack(top, fightPicker);
		stack(top, emptyLabel);
		add(top, BorderLayout.NORTH);
		add(content, BorderLayout.CENTER);

		JPanel summary = grid();
		stat(summary, "Fight time", fightTime);
		stat(summary, "Total DPS", fightDps);
		stat(summary, "Damage", fightDamage);
		stat(summary, "Highest hit", fightMax);
		stack(content, summary);

		JPanel shield = grid();
		stat(shield, "Shield damage", shieldDamage);
		shield.setToolTipText("<html>Damage to Phantom Muspah's shield, from any source.<br>"
			+ "Not counted in damage, DPS, swings or highest hit.</html>");
		stack(shieldSection, shield);
		shieldSection.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(shieldSection);

		JLabel dotHeading = heading("DoT Damage");
		String dotHelp = "<html>Poison, venom and burn on targets you attacked.<br>"
			+ "Not counted in damage, DPS, swings or highest hit.</html>";
		dotHeading.setToolTipText(dotHelp);
		stack(dotSection, dotHeading);
		JPanel dotSummary = grid();
		stat(dotSummary, "DoT Damage", dotDamage);
		stat(dotSummary, "DoT DPS", dotDps);
		dotSummary.setToolTipText(dotHelp);
		stack(dotSection, dotSummary);
		stack(dotSection, withHeader(table(dotSources, 0, 44, 36, 28)));
		dotSection.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(dotSection);

		JLabel uptimeHeading = heading("Prayer uptime (beta)");
		uptimeHeading.setToolTipText("<html>Your attacks made with an offensive prayer for their style.<br>"
			+ "Only crossbows and the Twinflame staff are recognised so far.</html>");
		stack(uptimeSection, uptimeHeading);
		stack(uptimeSection, withHeader(table(uptimeRows, 0, 54, 40)));
		uptimeSection.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(uptimeSection);

		JLabel resourceHeading = heading("Your resources");
		String resourceHelp = "<html>Prayer lost includes any drained by monsters.<br>"
			+ "Ammunition picked back up is not subtracted.</html>";
		resourceHeading.setToolTipText(resourceHelp);
		stack(resourceSection, resourceHeading);
		JPanel prayer = grid();
		stat(prayer, "Prayer lost", prayerLost);
		stat(prayer, "Lost per minute", prayerRate);
		stat(prayer, "Prayer restored", prayerRestored);
		prayer.setToolTipText(resourceHelp);
		stack(resourceSection, prayer);
		ammoTable = withHeader(table(ammo, 0, 44));
		stack(resourceSection, ammoTable);
		resourceSection.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(resourceSection);

		playerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		playerTable.setRowSelectionAllowed(true);
		// A list of players is only worth the room when there can be more than one.
		if (Features.MULTIPLAYER)
		{
			stack(content, heading("Players"));
			stack(content, withHeader(playerTable));
		}

		stack(content, playerHeading);
		JPanel detail = grid();
		stat(detail, "DPS", dps);
		stat(detail, "Last 60s", recentDps);
		stat(detail, "Damage", damage);
		if (Features.MULTIPLAYER)
		{
			stat(detail, "Share", share);
		}
		stat(detail, "Highest hit", maxHit);
		stat(detail, "Highest hit on", maxHitTarget);
		stat(detail, "Max hits rolled", maxRolls);
		stat(detail, "Swings", swings);
		stat(detail, "Zero hits", zeroHits);
		stat(detail, "Accuracy", accuracy);
		stat(detail, "Average hit", averageHit);
		stack(content, detail);

		stack(content, heading("DPS over time"));
		stack(content, graph);
		stack(content, heading("By target"));
		stack(content, withHeader(table(targets, 0, 44, 28, 32)));
		stack(content, heading("Recent hits"));
		stack(content, withHeader(table(hitLog, 1, 44, 32)));

		fightPicker.addActionListener(e ->
		{
			int index = fightPicker.getSelectedIndex();
			if (!updating && index >= 0)
			{
				pinnedFight = index == 0 ? null : encounters.get(index).id;
				showSelected();
			}
		});
		fightPicker.addPopupMenuListener(new PopupMenuListener()
		{
			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e)
			{
			}

			@Override
			public void popupMenuWillBecomeInvisible(PopupMenuEvent e)
			{
				// Later, so the user's choice is applied before the list is replaced.
				SwingUtilities.invokeLater(() ->
				{
					if (pending != null)
					{
						pending.run();
					}
				});
			}

			@Override
			public void popupMenuCanceled(PopupMenuEvent e)
			{
			}
		});
		playerTable.getSelectionModel().addListSelectionListener(e ->
		{
			int row = playerTable.getSelectedRow();
			EncounterStats encounter = selectedFight();
			if (!updating && !e.getValueIsAdjusting() && row >= 0 && encounter != null)
			{
				PlayerStats player = encounter.players.get(row);
				pinnedPlayer = player.isSelf() ? null : player.name;
				showSelected();
			}
		});

		update(Collections.emptyList(), null, true);
	}

	/**
	 * @param latest newest first
	 * @param hidden the latest fight left out of the list, or null
	 */
	public void update(List<EncounterStats> latest, EncounterStats hidden, boolean bossesOnly)
	{
		// The button and message do not disturb an open fight list, so they update at once.
		keepButton.setVisible(hidden != null);
		if (hidden != null)
		{
			String what = hidden.title + " (" + Format.duration(hidden.durationMs) + ")";
			keepButton.setText("Keep last fight: " + hidden.title);
			keepButton.setToolTipText("Add " + what + " to this list, and to the logs if saving is on");
		}
		emptyLabel.setText(bossesOnly
			? "<html><body style='width: 150px'>No boss fights yet. Other fights show on the overlay only.</body></html>"
			: "<html><body style='width: 150px'>No fights yet. Attack something to start one.</body></html>");
		if (fightPicker.isPopupVisible())
		{
			pending = () -> update(latest, hidden, bossesOnly);
			return;
		}
		pending = null;
		encounters = latest;
		updating = true;
		SimpleDateFormat clock = new SimpleDateFormat("HH:mm");
		DefaultComboBoxModel<String> names = new DefaultComboBoxModel<>();
		for (EncounterStats e : encounters)
		{
			String when = e.active ? "Now" : clock.format(new Date(e.startTime));
			// The id keeps labels unique; a combo box confuses identical entries.
			String length = e.active ? "" : " (" + Format.duration(e.durationMs) + ")";
			names.addElement(when + "  " + e.title + length + "  #" + e.id);
		}
		fightPicker.setModel(names);
		int index = pinnedIndex();
		if (index >= 0)
		{
			fightPicker.setSelectedIndex(index);
		}
		else
		{
			pinnedFight = null;
		}
		updating = false;
		showSelected();
	}

	private int pinnedIndex()
	{
		if (encounters.isEmpty())
		{
			return -1;
		}
		if (pinnedFight == null)
		{
			return 0;
		}
		for (int i = 0; i < encounters.size(); i++)
		{
			if (encounters.get(i).id == pinnedFight)
			{
				return i;
			}
		}
		return -1;
	}

	private EncounterStats selectedFight()
	{
		int index = fightPicker.getSelectedIndex();
		return index >= 0 && index < encounters.size() ? encounters.get(index) : null;
	}

	private void showSelected()
	{
		clock.stop();
		EncounterStats encounter = selectedFight();
		boolean any = encounter != null;
		content.setVisible(any);
		fightPicker.setVisible(any);
		emptyLabel.setVisible(!any);
		if (!any)
		{
			return;
		}

		showFightTime();
		if (encounter.active)
		{
			clock.start();
		}
		fightDps.setText(Format.dps(encounter.dps));
		fightDamage.setText(Format.number(encounter.totalDamage));
		fightMax.setText(Integer.toString(encounter.maxHit));
		fightMax.setToolTipText(encounter.maxHitPlayer);
		shieldSection.setVisible(encounter.shieldDamage > 0);
		shieldDamage.setText(Format.number(encounter.shieldDamage));
		showDot(encounter.dot);
		showUptime(encounter.uptime);
		showResources(encounter.resources);

		PlayerStats selected = pinnedPlayer == null ? null : encounter.player(pinnedPlayer);
		if (selected == null)
		{
			selected = encounter.players.stream().filter(PlayerStats::isSelf).findFirst()
				.orElse(encounter.players.get(0));
		}

		updating = true;
		players.setRowCount(0);
		for (PlayerStats p : encounter.players)
		{
			players.addRow(new Object[]{p.name, Format.decimal(p.getDps()), p.getMaxHit(), p.getSwings(),
				p.isUnattributed() ? "-" : Format.percent(p.getShare())});
		}
		int row = encounter.players.indexOf(selected);
		playerTable.setRowSelectionInterval(row, row);
		updating = false;

		showPlayer(encounter, selected);
		revalidate();
		repaint();
	}

	private void showUptime(PrayerUptime uptime)
	{
		uptimeSection.setVisible(!uptime.isEmpty());
		uptimeRows.setRowCount(0);
		uptime.byStyle.forEach((style, count) -> addUptimeRow(style.toString(), count));
		if (uptime.byStyle.size() > 1)
		{
			addUptimeRow("All", uptime.total);
		}
	}

	private void addUptimeRow(String label, PrayerUptime.Count count)
	{
		uptimeRows.addRow(new Object[]{label, count.getPrayed() + "/" + count.getAttacks(),
			Format.percent(count.getRate())});
	}

	private void showResources(ResourceStats resources)
	{
		resourceSection.setVisible(!resources.isEmpty());
		prayerLost.setText(Format.number(resources.prayerLost));
		prayerRate.setText(resources.prayerLostPerMinute == 0 ? "-" : Format.decimal(resources.prayerLostPerMinute));
		prayerRestored.setText(Format.number(resources.prayerRestored));
		ammo.setRowCount(0);
		resources.ammo.forEach((item, used) -> ammo.addRow(new Object[]{item, Format.number(used)}));
		ammoTable.setVisible(!resources.ammo.isEmpty());
	}

	/** The section only takes up room in fights that had damage over time. */
	private void showDot(DotStats dot)
	{
		dotSection.setVisible(dot.total > 0);
		dotDamage.setText(Format.number(dot.total));
		dotDps.setText(Format.dps(dot.dps));
		dotSources.setRowCount(0);
		for (DotStats.Source source : dot.sources)
		{
			dotSources.addRow(new Object[]{source.target, source.type, Format.number(source.getDamage()),
				source.getTicks()});
		}
	}

	private void showPlayer(EncounterStats encounter, PlayerStats player)
	{
		playerHeading.setText(player.name);
		dps.setText(Format.dps(player.getDps()));
		recentDps.setText(Format.dps(player.getRecentDps()));
		damage.setText(Format.number(player.getDamage()));
		share.setText(player.isUnattributed() ? "-" : Format.percent(player.getShare()));
		maxHit.setText(Integer.toString(player.getMaxHit()));
		maxHitTarget.setText(player.getMaxHit() == 0 ? "-" : player.getMaxHitTarget());
		maxHitTarget.setToolTipText(maxHitTarget.getText());
		swings.setText(Integer.toString(player.getSwings()));
		zeroHits.setText(Integer.toString(player.getZeroHits()));
		maxRolls.setText(Integer.toString(player.getMaxRolls()));
		accuracy.setText(Format.percent(player.getAccuracy()));
		averageHit.setText(Format.decimal(player.getAverageHit()));

		graph.show(player.getHits(), encounter.startTime, encounter.durationMs);

		targets.setRowCount(0);
		for (TargetStats t : player.getTargets())
		{
			targets.addRow(new Object[]{t.name, Format.number(t.getDamage()), t.getSwings(), t.getMaxHit()});
		}

		hitLog.setRowCount(0);
		List<Hit> recent = new ArrayList<>(player.getHits());
		Collections.reverse(recent);
		for (Hit hit : recent.subList(0, Math.min(RECENT_HITS, recent.size())))
		{
			hitLog.addRow(new Object[]{Format.duration(hit.time - encounter.startTime), hit.target, hit.amount});
		}
	}

	/** Asks before clearing, with Cancel selected so that a stray key press keeps the fights. */
	private boolean confirmClear()
	{
		Object[] options = {"Clear", "Cancel"};
		return JOptionPane.showOptionDialog(this,
			"<html>Clear all fights from this panel, including any fight in progress?<br>"
				+ "Saved fight logs are kept.</html>",
			"Clear fights", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1])
			== 0;
	}

	private void showFightTime()
	{
		EncounterStats encounter = selectedFight();
		if (encounter != null)
		{
			fightTime.setText(Format.duration(encounter.elapsedMs(System.currentTimeMillis())));
		}
	}

	/** For when the plugin stops, so nothing is left running. */
	public void stopClock()
	{
		clock.stop();
	}

	/** A three-bar chart for the toolbar. */
	public static BufferedImage createIcon()
	{
		BufferedImage icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = icon.createGraphics();
		g.setColor(new Color(0xE91E63));
		g.fillRect(1, 2, 14, 3);
		g.setColor(new Color(0xFF9800));
		g.fillRect(1, 7, 10, 3);
		g.setColor(new Color(0x64B5F6));
		g.fillRect(1, 12, 6, 3);
		g.dispose();
		return icon;
	}

	private static JPanel column()
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setOpaque(false);
		return panel;
	}

	private static void stack(JPanel column, JComponent child)
	{
		child.setAlignmentX(Component.LEFT_ALIGNMENT);
		child.setMaximumSize(new Dimension(Integer.MAX_VALUE, child instanceof JLabel ? 40 : child.getMaximumSize().height));
		if (child instanceof JComboBox || child instanceof DamageGraph || child.getLayout() instanceof GridLayout)
		{
			child.setMaximumSize(new Dimension(Integer.MAX_VALUE, child.getPreferredSize().height));
		}
		column.add(child);
		column.add(Box.createVerticalStrut(6));
	}

	/** A table inside a column, with its header and a height that follows its rows. */
	private static JPanel withHeader(JTable table)
	{
		JPanel panel = new JPanel(new BorderLayout())
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		panel.add(table.getTableHeader(), BorderLayout.NORTH);
		panel.add(table, BorderLayout.CENTER);
		return panel;
	}

	private static JPanel grid()
	{
		JPanel panel = new JPanel(new GridLayout(0, 2, 6, 2));
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		panel.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		return panel;
	}

	/** Adds a row to a grid. The grid is sized when it is added, so fill it first or let it grow. */
	private static void stat(JPanel grid, String name, JLabel value)
	{
		JLabel label = new JLabel(name);
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setFont(FontManager.getRunescapeSmallFont());
		value.setForeground(Color.WHITE);
		value.setFont(FontManager.getRunescapeSmallFont());
		value.setHorizontalAlignment(SwingConstants.RIGHT);
		grid.add(label);
		grid.add(value);
	}

	private static JLabel heading(String text)
	{
		JLabel label = new JLabel(text);
		label.setForeground(ColorScheme.BRAND_ORANGE);
		label.setFont(FontManager.getRunescapeBoldFont());
		return label;
	}

	private static JButton button(String text, String tooltip, Runnable onClick)
	{
		JButton button = new JButton(text);
		button.setToolTipText(tooltip);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.setMargin(new java.awt.Insets(2, 2, 2, 2));
		button.setFocusable(false);
		button.addActionListener(e -> onClick.run());
		return button;
	}

	private static DefaultTableModel model(String... columns)
	{
		return new DefaultTableModel(columns, 0)
		{
			@Override
			public boolean isCellEditable(int row, int column)
			{
				return false;
			}
		};
	}

	/**
	 * @param stretch the column that takes the spare width
	 * @param widths fixed widths for the other columns, in order
	 */
	private static JTable table(DefaultTableModel model, int stretch, int... widths)
	{
		JTable table = new JTable(model)
		{
			@Override
			public String getToolTipText(java.awt.event.MouseEvent event)
			{
				int row = rowAtPoint(event.getPoint());
				int column = columnAtPoint(event.getPoint());
				return row < 0 || column < 0 ? null : String.valueOf(getValueAt(row, column));
			}
		};
		table.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		table.setForeground(Color.WHITE);
		table.setFont(FontManager.getRunescapeSmallFont());
		table.setShowGrid(false);
		table.setRowSelectionAllowed(false);
		table.setFocusable(false);
		table.setRowHeight(18);
		table.getTableHeader().setFont(FontManager.getRunescapeSmallFont());
		table.getTableHeader().setReorderingAllowed(false);
		table.getTableHeader().setResizingAllowed(false);

		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		int next = 0;
		for (int i = 0; i < model.getColumnCount(); i++)
		{
			if (i == stretch)
			{
				continue;
			}
			TableColumn column = table.getColumnModel().getColumn(i);
			column.setMinWidth(widths[next]);
			column.setMaxWidth(widths[next]);
			column.setCellRenderer(right);
			next++;
		}
		return table;
	}
}

package com.gmail.val59000mc.scoreboard;

import com.gmail.val59000mc.configuration.MainConfig;
import com.gmail.val59000mc.game.GameManager;
import com.gmail.val59000mc.game.handlers.ScoreboardHandler;
import com.gmail.val59000mc.players.UhcPlayer;
import com.gmail.val59000mc.utils.Scheduler;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDisplayScoreboard;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerScoreboardObjective;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerScoreboardObjective.ObjectiveMode;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerScoreboardObjective.RenderType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateScore;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Per-connection scoreboards; never touches Folia's unsupported Bukkit scoreboard API. */
public final class FoliaScoreboard implements Runnable {

	private final UhcPlayer owner;
	private final Player player;
	private final ScoreboardHandler handler;
	private final Map<UUID, String> names = new HashMap<>();
	private ScoreboardType type;
	private int lineCount;
	private boolean initialized;

	public FoliaScoreboard(UhcPlayer owner, Player player, ScoreboardHandler handler) {
		this.owner = owner;
		this.player = player;
		this.handler = handler;
	}

	public static boolean isAvailable() {
		var api = PacketEvents.getAPI();
		return api != null && api.isInitialized() && !api.isTerminated()
			&& !api.getVersion().isOlderThan(new com.github.retrooper.packetevents.util.PEVersion(2, 14, 0));
	}

	private void send(PacketWrapper<?> packet) { PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet); }
	private static Component text(String value) { return LegacyComponentSerializer.legacySection().deserialize(value); }

	private void objective(String name, ObjectiveMode mode, String title, RenderType render) {
		send(new WrapperPlayServerScoreboardObjective(name, mode, text(title), render));
	}

	private void score(String objective, String name, int value, Component display) {
		send(new WrapperPlayServerUpdateScore(name, WrapperPlayServerUpdateScore.Action.CREATE_OR_UPDATE_ITEM,
			objective, value, display, null));
	}

	@Override
	public void run() {
		if (!player.isOnline() || !isAvailable()) return;
		owner.setCachedHealth(player.getHealth() + player.getAbsorptionAmount());
		GameManager game = GameManager.getGameManager();
		MainConfig config = game.getConfig();
		ScoreboardLayout layout = game.getScoreboardManager().getScoreboardLayout();
		ScoreboardType nextType = handler.getPlayerScoreboardType(owner);
		List<String> lines = layout.getLines(nextType);
		if (type != nextType || lineCount != lines.size()) {
			if (type != null) objective("uhc_info", ObjectiveMode.REMOVE, "", RenderType.INTEGER);
			type = nextType;
			lineCount = lines.size();
			objective("uhc_info", ObjectiveMode.CREATE, layout.getTitle(), RenderType.INTEGER);
			send(new WrapperPlayServerDisplayScoreboard(1, "uhc_info"));
		}
		if (!initialized) {
			if (config.get(MainConfig.HEARTS_ON_TAB)) {
				objective("uhc_tab", ObjectiveMode.CREATE, "Health", "hearts".equals(config.get(MainConfig.HEARTS_ON_TAB_RENDER_TYPE)) ? RenderType.HEARTS : RenderType.INTEGER);
				send(new WrapperPlayServerDisplayScoreboard(0, "uhc_tab"));
			}
			if (config.get(MainConfig.HEARTS_BELOW_NAME)) {
				objective("uhc_health", ObjectiveMode.CREATE, ChatColor.RED + "\u2764", RenderType.INTEGER);
				send(new WrapperPlayServerDisplayScoreboard(2, "uhc_health"));
			}
			initialized = true;
		}
		for (int i = 0; i < lines.size(); i++) {
			String value = game.getScoreboardManager().translatePlaceholders(lines.get(i), owner, player);
			score("uhc_info", "uhc_line_" + i, i, text(value));
		}
		for (UhcPlayer subject : game.getPlayerManager().getPlayersList()) {
			String name = subject.getName();
			String previous = names.put(subject.getUuid(), name);
			String teamId = "u" + subject.getUuid().toString().replace("-", "").substring(0, 15);
			if (previous != null && !previous.equals(name)) {
				send(new WrapperPlayServerTeams(teamId, TeamMode.REMOVE, Optional.empty(), List.of()));
				previous = null;
			}
			boolean friend = owner.isInTeamWith(subject);
			ChatColor color = subject.isDead() || subject.isWaiting() ? ChatColor.GRAY
				: config.get(MainConfig.TEAM_COLORS) ? subject.getTeam().getColor() : friend ? ChatColor.GREEN : ChatColor.RED;
			String prefix = config.get(MainConfig.TEAM_COLORS) && subject.isPlaying() ? subject.getTeam().getPrefix() : color.toString();
			NamedTextColor namedColor = NamedTextColor.NAMES.value(color.name().toLowerCase(java.util.Locale.ROOT));
			ScoreBoardTeamInfo info = new ScoreBoardTeamInfo(Component.empty(), text(prefix), text(ChatColor.RESET.toString()),
				config.get(MainConfig.DISABLE_ENEMY_NAMETAGS) && !friend && subject.isPlaying() ? NameTagVisibility.NEVER : NameTagVisibility.ALWAYS,
				CollisionRule.ALWAYS, namedColor == null ? NamedTextColor.WHITE : namedColor, OptionData.ALL);
			send(new WrapperPlayServerTeams(teamId, previous == null ? TeamMode.CREATE : TeamMode.UPDATE, info, List.of(name)));
			if (config.get(MainConfig.HEARTS_ON_TAB)) score("uhc_tab", name, (int) Math.ceil(subject.getCachedHealth()), null);
			if (config.get(MainConfig.HEARTS_BELOW_NAME)) score("uhc_health", name, (int) Math.ceil(subject.getCachedHealth()), null);
		}
		Scheduler.entityLater(player, this, 20);
	}
}

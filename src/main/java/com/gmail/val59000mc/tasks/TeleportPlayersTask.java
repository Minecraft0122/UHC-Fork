package com.gmail.val59000mc.tasks;

import com.gmail.val59000mc.exceptions.UhcPlayerNotOnlineException;
import com.gmail.val59000mc.game.GameManager;
import com.gmail.val59000mc.players.UhcPlayer;
import com.gmail.val59000mc.players.UhcTeam;
import com.gmail.val59000mc.utils.LocationUtils;

import java.util.logging.Logger;

import org.bukkit.entity.Player;

public class TeleportPlayersTask implements Runnable{

	private static final Logger LOGGER = Logger.getLogger(TeleportPlayersTask.class.getCanonicalName());

	private final GameManager gameManager;
	private final UhcTeam team;

	public TeleportPlayersTask(GameManager gameManager, UhcTeam team) {
		this.gameManager = gameManager;
		this.team = team;
	}

	public java.util.concurrent.CompletableFuture<Void> runAsync() {
		java.util.List<java.util.concurrent.CompletableFuture<Void>> futures = new java.util.ArrayList<>();
		for (UhcPlayer member : team.getMembers()) {
			Player player = org.bukkit.Bukkit.getPlayer(member.getUuid());
			if (player == null) continue;
			member.freezePlayer(team.getStartingLocation());
			futures.add(com.gmail.val59000mc.utils.Scheduler.teleport(player, team.getStartingLocation()).thenCompose(success -> {
				if (!success) return java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("Teleport failed: " + member.getRealName()));
				return com.gmail.val59000mc.utils.Scheduler.entityFuture(player, () -> {
					gameManager.getPlayerManager().setPlayerStartPlaying(member);
					member.setHasBeenTeleportedToLocation(true);
				});
			}));
		}
		return java.util.concurrent.CompletableFuture.allOf(futures.toArray(new java.util.concurrent.CompletableFuture[0]));
	}

	@Override
	public void run() {

		for(UhcPlayer uhcPlayer : team.getMembers()){
			Player player;
			try {
				player = uhcPlayer.getPlayer();
			} catch (UhcPlayerNotOnlineException ignored) {
				continue;
			}

			LOGGER.info("Teleporting " + player.getName() + " to " + team.getStartingLocation());

			uhcPlayer.freezePlayer(team.getStartingLocation());

			UhcPlayer.teleport(player, LocationUtils.withSameDirection(team.getStartingLocation(), player));

			gameManager.getPlayerManager().setPlayerStartPlaying(uhcPlayer);

			uhcPlayer.setHasBeenTeleportedToLocation(true);
		}
	}

}

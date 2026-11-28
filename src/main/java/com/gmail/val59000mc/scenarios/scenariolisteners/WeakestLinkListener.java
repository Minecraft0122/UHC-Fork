package com.gmail.val59000mc.scenarios.scenariolisteners;

import com.gmail.val59000mc.events.UhcTimeEvent;
import com.gmail.val59000mc.exceptions.UhcPlayerNotOnlineException;
import com.gmail.val59000mc.languages.Lang;
import com.gmail.val59000mc.players.UhcPlayer;
import com.gmail.val59000mc.scenarios.Option;
import com.gmail.val59000mc.scenarios.ScenarioListener;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;

public class WeakestLinkListener extends ScenarioListener{

	@Option
	private long delay = 10*60;

	@EventHandler
	public void onUhcTime(UhcTimeEvent e){
		// Run every minute
		if (e.getTotalTime() % delay != 0){
			return;
		}

		if (com.gmail.val59000mc.utils.Scheduler.isFolia()) {
			java.util.Map<UhcPlayer, Double> health = new java.util.concurrent.ConcurrentHashMap<>();
			java.util.List<java.util.concurrent.CompletableFuture<Void>> snapshots = new java.util.ArrayList<>();
			for (UhcPlayer member : getPlayerManager().getOnlinePlayingPlayers()) {
				java.util.concurrent.CompletableFuture<Void> ready = new java.util.concurrent.CompletableFuture<>();
				snapshots.add(ready);
				org.bukkit.entity.Player player = org.bukkit.Bukkit.getPlayer(member.getUuid());
				if (player == null) { ready.complete(null); continue; }
				var task = player.getScheduler().run(com.gmail.val59000mc.UhcCore.getPlugin(), ignored -> {
					if (member.isPlaying()) health.put(member, player.getHealth());
					ready.complete(null);
				}, () -> ready.complete(null));
				if (task == null) ready.complete(null);
			}
			java.util.concurrent.CompletableFuture.allOf(snapshots.toArray(new java.util.concurrent.CompletableFuture[0])).thenRun(() -> {
				double minimum = health.values().stream().mapToDouble(Double::doubleValue).min().orElse(Double.NaN);
				java.util.List<UhcPlayer> lowest = health.entrySet().stream().filter(entry -> entry.getValue() == minimum).map(java.util.Map.Entry::getKey).toList();
				if (lowest.size() == 1) lowest.get(0).withPlayer(player -> {
					if (!lowest.get(0).isPlaying()) return;
					player.setHealth(0);
					getGameManager().broadcastMessage(Lang.SCENARIO_WEAKESTLINK_KILL.replace("%player%", lowest.get(0).getName()));
				});
			});
			return;
		}

		UhcPlayer lowest = getLowestHealthPlayer();

		// Two or more players share the lowest health.
		if (lowest == null){
			return;
		}

		// Kill player
		try {
			Player player = lowest.getPlayer();
			player.setHealth(0);
		} catch (UhcPlayerNotOnlineException ignored) {
			// Shouldn't happen
		}

		getGameManager().broadcastMessage(Lang.SCENARIO_WEAKESTLINK_KILL.replace("%player%", lowest.getName()));
	}

	private UhcPlayer getLowestHealthPlayer(){
		UhcPlayer lowestPlayer = null;
		double lowestHealth = 0;

		// Look for player with lowest health.
		for (UhcPlayer uhcPlayer : getPlayerManager().getOnlinePlayingPlayers()){
			try {
				if (lowestPlayer == null){
					lowestPlayer = uhcPlayer;
					lowestHealth = uhcPlayer.getPlayer().getHealth();
				}else {
					double playerHealth = uhcPlayer.getPlayer().getHealth();
					if (playerHealth < lowestHealth){
						lowestPlayer = uhcPlayer;
						lowestHealth = playerHealth;
					}
				}
			} catch (UhcPlayerNotOnlineException ignored) {
				// Shouldn't happen
			}
		}

		// Check for player with same health.
		for (UhcPlayer uhcPlayer : getPlayerManager().getOnlinePlayingPlayers()){
			// Don't check itself
			if (lowestPlayer == uhcPlayer){
				continue;
			}

			// Check for player with same health, if it exists return null.
			try {
				if (lowestHealth == uhcPlayer.getPlayer().getHealth()){
					return null;
				}
			} catch (UhcPlayerNotOnlineException ignored) {
				// Shouldn't happen
			}
		}

		return lowestPlayer;
	}

}

package com.gmail.val59000mc.tasks;

import com.gmail.val59000mc.UhcCore;
import com.gmail.val59000mc.game.GameManager;
import com.gmail.val59000mc.players.PlayerManager;
import com.gmail.val59000mc.players.UhcPlayer;
import com.gmail.val59000mc.players.UhcTeam;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TeleportPlayersTaskTest {

	@Test
	void teamIsReadyOnlyAfterSuccessfulTeleportAndOwnerInitialization() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			UhcPlayer member = mock(UhcPlayer.class);
			Player player = mock(Player.class);
			UUID uuid = UUID.randomUUID();
			when(member.getUuid()).thenReturn(uuid);
			bukkit.when(() -> Bukkit.getPlayer(uuid)).thenReturn(player);
			UhcTeam team = mock(UhcTeam.class);
			when(team.getMembers()).thenReturn(List.of(member));
			when(team.getStartingLocation()).thenReturn(new Location(mock(World.class), 5, 80, 10));
			GameManager game = mock(GameManager.class);
			PlayerManager players = mock(PlayerManager.class);
			when(game.getPlayerManager()).thenReturn(players);
			EntityScheduler scheduler = mock(EntityScheduler.class);
			when(player.getScheduler()).thenReturn(scheduler);
			Queue<Runnable> queue = new ArrayDeque<>();
			when(scheduler.run(isNull(), any(), any())).thenAnswer(call -> {
				java.util.function.Consumer<ScheduledTask> action = call.getArgument(1);
				queue.add(() -> action.accept(mock(ScheduledTask.class)));
				return mock(ScheduledTask.class);
			});
			CompletableFuture<Boolean> move = new CompletableFuture<>();
			when(player.teleportAsync(any(Location.class))).thenReturn(move);
			CompletableFuture<Void> result = new TeleportPlayersTask(game, team).runAsync();
			assertFalse(result.isDone());
			queue.remove().run();
			move.complete(true);
			assertFalse(result.isDone());
			verifyNoInteractions(players);
			verify(member, never()).setHasBeenTeleportedToLocation(true);
			queue.remove().run();
			assertTrue(result.isDone());
			assertFalse(result.isCompletedExceptionally());
			verify(players).setPlayerStartPlaying(member);
			verify(member).setHasBeenTeleportedToLocation(true);
		}
	}

	@Test
	void rejectedTeleportCannotMarkPlayerReady() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			UhcPlayer member = mock(UhcPlayer.class);
			UUID uuid = UUID.randomUUID();
			when(member.getUuid()).thenReturn(uuid);
			Player player = mock(Player.class);
			bukkit.when(() -> Bukkit.getPlayer(uuid)).thenReturn(player);
			bukkit.when(() -> Bukkit.isOwnedByCurrentRegion(player)).thenReturn(true);
			when(player.teleportAsync(any(Location.class))).thenReturn(CompletableFuture.completedFuture(false));
			UhcTeam team = mock(UhcTeam.class);
			when(team.getMembers()).thenReturn(List.of(member));
			when(team.getStartingLocation()).thenReturn(new Location(mock(World.class), 0, 80, 0));
			GameManager game = mock(GameManager.class);
			assertTrue(new TeleportPlayersTask(game, team).runAsync().isCompletedExceptionally());
			verify(member, never()).setHasBeenTeleportedToLocation(true);
			verifyNoInteractions(game);
		}
	}
}

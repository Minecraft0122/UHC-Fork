package com.gmail.val59000mc.utils;

import com.gmail.val59000mc.UhcCore;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.RegionScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SchedulerTest {

	@Test
	void crossRegionTeleportWaitsForOwnerAndPreservesFailure() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			UhcCore plugin = mock(UhcCore.class);
			core.when(UhcCore::getPlugin).thenReturn(plugin);
			Entity entity = mock(Entity.class);
			EntityScheduler scheduler = mock(EntityScheduler.class);
			when(entity.getScheduler()).thenReturn(scheduler);
			Location destination = new Location(mock(World.class), 5, 80, 10);
			CompletableFuture<Boolean> teleport = new CompletableFuture<>();
			when(entity.teleportAsync(any(Location.class))).thenReturn(teleport);
			java.util.List<Consumer<ScheduledTask>> queue = new java.util.ArrayList<>();
			when(scheduler.run(eq(plugin), any(), any())).thenAnswer(call -> { queue.add(call.getArgument(1)); return mock(ScheduledTask.class); });
			CompletableFuture<Boolean> result = Scheduler.teleport(entity, destination);
			verify(entity, never()).teleportAsync(any(Location.class));
			assertFalse(result.isDone());
			destination.setX(999);
			queue.getFirst().accept(mock(ScheduledTask.class));
			verify(entity).teleportAsync(argThat(location -> location.getX() == 5));
			assertFalse(result.isDone());
			teleport.complete(false);
			assertFalse(result.join());
			verify(entity, never()).teleport(any(Location.class));
		}
	}

	@Test
	void retiredPlayerCompletesTeleportWithoutHanging() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			Entity entity = mock(Entity.class);
			when(entity.getScheduler()).thenReturn(mock(EntityScheduler.class));
			assertFalse(Scheduler.teleport(entity, new Location(mock(World.class), 0, 80, 0)).join());
			verify(entity, never()).teleportAsync(any(Location.class));
		}
	}

	@Test
	void regionCallbackWaitsForChunkAndRunsOnRegionScheduler() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			World world = mock(World.class);
			Location target = new Location(world, 160, 64, -160);
			CompletableFuture<org.bukkit.Chunk> chunk = new CompletableFuture<>();
			when(world.getChunkAtAsync(any(Location.class))).thenReturn(chunk);
			RegionScheduler scheduler = mock(RegionScheduler.class);
			bukkit.when(Bukkit::getRegionScheduler).thenReturn(scheduler);
			AtomicBoolean invoked = new AtomicBoolean();
			CompletableFuture<Void> result = Scheduler.region(target, () -> invoked.set(true));
			verifyNoInteractions(scheduler);
			chunk.complete(mock(org.bukkit.Chunk.class));
			org.mockito.ArgumentCaptor<Runnable> action = org.mockito.ArgumentCaptor.forClass(Runnable.class);
			verify(scheduler).execute(isNull(), eq(target), action.capture());
			assertFalse(invoked.get());
			action.getValue().run();
			assertTrue(invoked.get());
			assertTrue(result.isDone());
		}
	}

	@Test
	void chunkFailureDoesNotRunWorldMutation() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			World world = mock(World.class);
			when(world.getChunkAtAsync(any(Location.class))).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("chunk failed")));
			AtomicBoolean invoked = new AtomicBoolean();
			assertTrue(Scheduler.region(new Location(world, 0, 64, 0), () -> invoked.set(true)).isCompletedExceptionally());
			assertFalse(invoked.get());
		}
	}

	@Test
	void globalTaskCannotRunOnArbitraryPlayerRegion() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class); MockedStatic<UhcCore> core = mockStatic(UhcCore.class)) {
			GlobalRegionScheduler scheduler = mock(GlobalRegionScheduler.class);
			bukkit.when(Bukkit::getGlobalRegionScheduler).thenReturn(scheduler);
			AtomicBoolean invoked = new AtomicBoolean();
			Scheduler.global(() -> invoked.set(true));
			assertFalse(invoked.get());
			verify(scheduler).execute(isNull(), any(Runnable.class));
			bukkit.verify(Bukkit::getScheduler, never());
		}
	}
}

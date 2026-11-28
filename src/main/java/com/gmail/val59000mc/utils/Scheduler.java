package com.gmail.val59000mc.utils;

import com.gmail.val59000mc.UhcCore;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Separates match timers, entity work, region work, and background I/O. */
public final class Scheduler {

	private static final boolean FOLIA = detectFolia();
	private static final AtomicInteger NEXT_ID = new AtomicInteger();
	private static final Map<Integer, ScheduledTask> TASKS = new ConcurrentHashMap<>();
	private Scheduler() {}

	private static boolean detectFolia() {
		try {
			Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
			return true;
		} catch (ClassNotFoundException ignored) {
			return false;
		}
	}

	public static boolean isFolia() { return FOLIA; }

	public static boolean owns(Entity entity) {
		return FOLIA ? Bukkit.isOwnedByCurrentRegion(entity) : Bukkit.isPrimaryThread();
	}

	public static CompletableFuture<Boolean> teleport(Entity entity, Location location) {
		Location target = location.clone();
		CompletableFuture<Boolean> result = new CompletableFuture<>();
		Runnable action = () -> {
			try {
				if (FOLIA) entity.teleportAsync(target).whenComplete((success, error) -> {
					if (error != null) result.completeExceptionally(error);
					else result.complete(success);
				});
				else result.complete(entity.teleport(target));
			} catch (Throwable error) { result.completeExceptionally(error); }
		};
		if (owns(entity)) action.run();
		else if (FOLIA) {
			ScheduledTask task = entity.getScheduler().run(UhcCore.getPlugin(), ignored -> action.run(), () -> result.complete(false));
			if (task == null) result.complete(false);
		} else runTask(UhcCore.getPlugin(), action);
		return result;
	}

	public static CompletableFuture<Boolean> teleport(Entity entity, Entity target) {
		CompletableFuture<Boolean> result = new CompletableFuture<>();
		Runnable action = () -> teleport(entity, target.getLocation()).whenComplete((success, error) -> {
			if (error == null) result.complete(success); else result.completeExceptionally(error);
		});
		if (owns(target)) action.run();
		else if (FOLIA) {
			ScheduledTask task = target.getScheduler().run(UhcCore.getPlugin(), ignored -> action.run(), () -> result.complete(false));
			if (task == null) result.complete(false);
		} else runTask(UhcCore.getPlugin(), action);
		return result;
	}

	public static void runTask(Plugin plugin, Runnable action) {
		runTaskLater(plugin, action, 1);
	}

	public static void runTaskLater(Plugin plugin, Runnable action, long ticks) {
		scheduleSyncDelayedTask(plugin, action, ticks);
	}

	public static int scheduleSyncDelayedTask(Plugin plugin, Runnable action, long ticks) {
		if (!FOLIA) return Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, action, ticks);
		int id = NEXT_ID.incrementAndGet();
		ScheduledTask task = Bukkit.getGlobalRegionScheduler().runDelayed(plugin, scheduled -> {
			TASKS.remove(id);
			action.run();
		}, Math.max(1, ticks));
		TASKS.put(id, task);
		return id;
	}

	public static void runTaskAsynchronously(Plugin plugin, Runnable action) {
		if (FOLIA) Bukkit.getAsyncScheduler().runNow(plugin, task -> action.run());
		else Bukkit.getScheduler().runTaskAsynchronously(plugin, action);
	}

	public static void scheduleAsyncDelayedTask(Plugin plugin, Runnable action, long ticks) {
		if (FOLIA) Bukkit.getAsyncScheduler().runDelayed(plugin, task -> action.run(), Math.max(1, ticks) * 50, TimeUnit.MILLISECONDS);
		else Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, action, ticks);
	}

	public static void cancelTask(int id) {
		if (!FOLIA) Bukkit.getScheduler().cancelTask(id);
		else {
			ScheduledTask task = TASKS.remove(id);
			if (task != null) task.cancel();
		}
	}

	public static void cancelAll(Plugin plugin) {
		if (FOLIA) {
			TASKS.values().forEach(ScheduledTask::cancel);
			TASKS.clear();
			Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
			Bukkit.getAsyncScheduler().cancelTasks(plugin);
		} else Bukkit.getScheduler().cancelTasks(plugin);
	}

	/** Execute immediately only if this thread owns the entity. */
	public static void entity(Entity entity, Runnable action) {
		if (FOLIA) {
			if (Bukkit.isOwnedByCurrentRegion(entity)) action.run();
			else entity.getScheduler().run(UhcCore.getPlugin(), task -> action.run(), null);
		} else if (Bukkit.isPrimaryThread()) action.run();
		else runTask(UhcCore.getPlugin(), action);
	}

	public static CompletableFuture<Void> entityFuture(Entity entity, Runnable action) {
		CompletableFuture<Void> result = new CompletableFuture<>();
		Runnable guarded = () -> {
			try { action.run(); result.complete(null); }
			catch (Throwable error) { result.completeExceptionally(error); }
		};
		Runnable retired = () -> result.completeExceptionally(new IllegalStateException("Entity retired before task execution"));
		if (owns(entity)) guarded.run();
		else if (FOLIA) {
			ScheduledTask task = entity.getScheduler().run(UhcCore.getPlugin(), ignored -> guarded.run(), retired);
			if (task == null) retired.run();
		} else runTask(UhcCore.getPlugin(), guarded);
		return result;
	}

	/** Always defer UI/event follow-up work, even if already on the owner thread. */
	public static void entityLater(Entity entity, Runnable action, long ticks) {
		if (FOLIA) entity.getScheduler().runDelayed(UhcCore.getPlugin(), task -> action.run(), null, Math.max(1, ticks));
		else runTaskLater(UhcCore.getPlugin(), action, ticks);
	}

	public static void consoleCommand(String command) {
		global(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
	}

	public static void global(Runnable action) {
		if (FOLIA) {
			if (Bukkit.isGlobalTickThread()) action.run();
			else Bukkit.getGlobalRegionScheduler().execute(UhcCore.getPlugin(), action);
		} else if (Bukkit.isPrimaryThread()) action.run();
		else runTask(UhcCore.getPlugin(), action);
	}

	/** Region tasks never grant access to entities in other regions. */
	public static CompletableFuture<Void> region(Location location, Runnable action) {
		Location target = location.clone();
		CompletableFuture<Void> result = new CompletableFuture<>();
		Runnable guarded = () -> {
			try { action.run(); result.complete(null); }
			catch (Throwable error) { result.completeExceptionally(error); }
		};
		if (!FOLIA) {
			if (Bukkit.isPrimaryThread()) guarded.run();
			else runTask(UhcCore.getPlugin(), guarded);
		} else if (Bukkit.isOwnedByCurrentRegion(target)) guarded.run();
		else target.getWorld().getChunkAtAsync(target).whenComplete((chunk, error) -> {
			if (error != null) result.completeExceptionally(error);
			else Bukkit.getRegionScheduler().execute(UhcCore.getPlugin(), target, guarded);
		});
		return result;
	}

	public static void regionLater(Location location, Runnable action, long ticks) {
		if (FOLIA) Bukkit.getRegionScheduler().runDelayed(UhcCore.getPlugin(), location, task -> action.run(), Math.max(1, ticks));
		else runTaskLater(UhcCore.getPlugin(), action, ticks);
	}

	/** Splits a cuboid into chunk-owned operations, including across region boundaries. */
	public static CompletableFuture<Void> blocks(Location min, Location max, java.util.function.Consumer<org.bukkit.block.Block> action) {
		java.util.List<CompletableFuture<Void>> tasks = new java.util.ArrayList<>();
		for (int cx = min.getBlockX() >> 4; cx <= max.getBlockX() >> 4; cx++) {
			for (int cz = min.getBlockZ() >> 4; cz <= max.getBlockZ() >> 4; cz++) {
				int x1 = Math.max(min.getBlockX(), cx << 4), x2 = Math.min(max.getBlockX(), (cx << 4) + 15);
				int z1 = Math.max(min.getBlockZ(), cz << 4), z2 = Math.min(max.getBlockZ(), (cz << 4) + 15);
				tasks.add(region(new Location(min.getWorld(), x1, min.getY(), z1), () -> {
					for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++)
						for (int y = min.getBlockY(); y <= max.getBlockY(); y++) action.accept(min.getWorld().getBlockAt(x, y, z));
				}));
			}
		}
		return CompletableFuture.allOf(tasks.toArray(new CompletableFuture[0]));
	}
}

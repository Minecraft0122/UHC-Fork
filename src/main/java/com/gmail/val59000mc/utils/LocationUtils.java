package com.gmail.val59000mc.utils;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

public class LocationUtils {

	private static final Logger LOGGER = Logger.getLogger(LocationUtils.class.getCanonicalName());

	/**
	 * Returns a copy of the specified location, with the yaw and pitch
	 * set to face the same direction as the specified entity.
	 *
	 * @param location the location
	 * @param entity the entity
	 * @return the resulting location
	 */
	public static Location withSameDirection(Location location, Entity entity) {
		final Location withSameDirection = location.clone();
		withSameDirection.setYaw(entity.getLocation().getYaw());
		withSameDirection.setPitch(entity.getLocation().getPitch());
		return withSameDirection;
	}

	/**
	 * Gets the Y-coordinate of the surface block at the given coordinates in a world.
	 *
	 * <p>
	 *     The exact implementation and behavior depends on the Minecraft
	 *     version, but some form of heightmap is used. The surface block will
	 *     generally be either a solid block, or a fluid, such as water or lava.
	 * </p>
	 *
	 * @param world the world for the coordinates
	 * @param x the X-coordinate
	 * @param z the Z-coordinate
	 * @return the Y-coordinate of the surface block at the X and Z coordinates
	 */
	public static int getSurfaceLevelAt(World world, int x, int z) {
		return world.getHighestBlockYAt(x, z);
	}

	/**
	 * Gets the Y-coordinate of the surface block at the given location.
	 *
	 * <p>
	 *     The exact implementation and behavior depends on the Minecraft
	 *     version, but some form of heightmap is used. The surface block will
	 *     generally be either a solid block, or a fluid, such as water or lava.
	 * </p>
	 *
	 * @param location the location to find the surface for
	 * @return the Y-coordinate of the surface block at the X and Z coordinates
	 */
	public static int getSurfaceLevelAt(Location location) {
		return getSurfaceLevelAt(location.getWorld(), location.getBlockX(), location.getBlockZ());
	}

	/**
	 * Gets the surface block at the given coordinates in a world.
	 *
	 * <p>
	 *     The exact implementation and behavior depends on the Minecraft
	 *     version, but some form of heightmap is used. The returned block will
	 *     generally be either a solid block, or a fluid, such as water or lava.
	 * </p>
	 *
	 * @param world the world for the coordinates
	 * @param x the X-coordinate
	 * @param z the Z-coordinate
	 * @return the surface block at the X and Z coordinates
	 */
	public static Block getSurfaceBlockAt(World world, int x, int z) {
		return world.getBlockAt(x, getSurfaceLevelAt(world, x, z), z);
	}

	/**
	 * Gets the surface block at the X and Z coordinates of the given location.
	 *
	 * <p>
	 *     The exact implementation and behavior depends on the Minecraft
	 *     version, but some form of heightmap is used. The returned block will
	 *     generally be either a solid block, or a fluid, such as water or lava.
	 * </p>
	 *
	 * @param location the location to find the surface for
	 * @return the surface block at the X and Z coordinates of the location
	 */
	public static Block getSurfaceBlockAt(Location location) {
		return getSurfaceBlockAt(location.getWorld(), location.getBlockX(), location.getBlockZ());
	}

	public static boolean isWithinBorder(Location loc){
		double border = loc.getWorld().getWorldBorder().getSize()/2;

		int x = loc.getBlockX();
		int z = loc.getBlockZ();

		if (x < 0) x = -x;
		if (z < 0) z = -z;

		return x < border && z < border;
	}

	/**
	 * Returns a random spawn location for the player in the specified world.
	 *
	 * <p>
	 *     The algorithm tries to pick a "safe" spawn location, but may fail to
	 *     do so in certain circumstances.
	 * </p>
	 *
	 * @param world the world to spawn in
	 * @param maxDistance the maximum allowed distance from the world origin in the X or Z direction
	 * @return the random spawn location
	 */
	public static Location getRandomSpawnLocation(World world, int maxDistance) {
		final int maxAttempts = 500;
		final int[] failedAttempts = new int[2 * maxAttempts];
		final int maxY = 200; // Workaround to stop people from spawning on top of lobby

		// Try to find safe spawn location at random
		for (int i = 0; i < maxAttempts; i++) {
			final int x = ThreadLocalRandom.current().nextInt(-maxDistance, maxDistance);
			final int z = ThreadLocalRandom.current().nextInt(-maxDistance, maxDistance);
			final Block safeSpawn = findSafeSpawnAt(world, x, z);
			if (safeSpawn != null && safeSpawn.getY() < maxY) {
				return safeSpawn.getLocation().add(0.5, 1, 0.5);
			}

			// Save location of failed attempt for debugging purposes
			failedAttempts[2*i] = x;
			failedAttempts[2*i + 1] = z;
		}

		// Otherwise, log failure and just pick a completely random location
		LOGGER.warning("Unable to find a safe spawn location");
		LOGGER.warning("World seed: " + world.getSeed());
		LOGGER.warning("failedAttempts: " + Arrays.toString(failedAttempts));

		final int x = ThreadLocalRandom.current().nextInt(-maxDistance, maxDistance);
		final int z = ThreadLocalRandom.current().nextInt(-maxDistance, maxDistance);
		if (world.getEnvironment() == Environment.NETHER) {
			return new Location(world, x, 64, z).add(0.5, 0, 0.5);
		} else {
			return new Location(world, x, getSurfaceLevelAt(world, x, z), z).add(0.5, 1, 0.5);
		}
	}

	/** Searches one loaded target chunk at a time on its owning region. */
	public static java.util.concurrent.CompletableFuture<Location> getRandomSpawnLocationAsync(World world, int maxDistance) {
		if (!Scheduler.isFolia()) {
			return java.util.concurrent.CompletableFuture.completedFuture(getRandomSpawnLocation(world, maxDistance));
		}
		if (maxDistance < 1) return java.util.concurrent.CompletableFuture.failedFuture(new IllegalArgumentException("Spawn radius must be positive"));
		return findRandomSpawn(world, maxDistance, 0);
	}

	private static java.util.concurrent.CompletableFuture<Location> findRandomSpawn(World world, int radius, int attempt) {
		if (attempt >= 500) return java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("No safe spawn found in " + world.getName()));
		int x = ThreadLocalRandom.current().nextInt(-radius, radius);
		int z = ThreadLocalRandom.current().nextInt(-radius, radius);
		Location target = new Location(world, x, 0, z);
		java.util.concurrent.CompletableFuture<Location> found = new java.util.concurrent.CompletableFuture<>();
		Scheduler.region(target, () -> {
			Block block = findSafeSpawnAt(world, x, z);
			found.complete(block != null && block.getY() < 200 ? block.getLocation().add(0.5, 1, 0.5) : null);
		}).exceptionally(error -> { found.completeExceptionally(error); return null; });
		return found.thenCompose(location -> location == null ? findRandomSpawn(world, radius, attempt + 1)
			: java.util.concurrent.CompletableFuture.completedFuture(location));
	}

	private static Block findSafeSpawnAt(World world, int x, int z) {
		if (world.getEnvironment() == Environment.NETHER) {
			// Search for a spawn location in the range [48, 112) on the Y-axis.
			// This range was picked based on experimentation. We don't want players
			// to spawn too low, because they might get stuck on an island in the
			// lava seas. We also don't need to search near the roof, and we
			// certainly don't want anyone to spawn on top of the roof.
			for (int y = 48; y < 112; y++) {
				final Block candidate = world.getBlockAt(x, y, z);
				if (isSafeToSpawnOn(candidate)) {
					return candidate;
				}
			}
			return null;
		} else {
			final Block candidate = getSurfaceBlockAt(world, x, z);
			if (isSafeToSpawnOn(candidate)) {
				return candidate;
			} else {
				return null;
			}
		}
	}

	private static boolean isSafeToSpawnOn(Block block) {
		Material type = block.getType();
		return type.isSolid()
			&& type != UniversalMaterial.CACTUS.getType()
			&& type != UniversalMaterial.MAGMA_BLOCK.getType()
			&& type != UniversalMaterial.CAMPFIRE.getType()
			&& type != UniversalMaterial.SOUL_CAMPFIRE.getType()
			&& isSafeToSpawnInside(block.getRelative(0, 1, 0))
			&& isSafeToSpawnInside(block.getRelative(0, 2, 0));
	}

	private static boolean isSafeToSpawnInside(Block block) {
		Material type = block.getType();
		return !type.isSolid()
			&& !type.isOccluding()
			&& !block.isLiquid()
			&& type != UniversalMaterial.FIRE.getType()
			&& type != UniversalMaterial.SOUL_FIRE.getType()
			&& type != UniversalMaterial.POWDER_SNOW.getType()
			&& type != UniversalMaterial.NETHER_PORTAL.getType()
			&& type != UniversalMaterial.END_PORTAL.getType()
			&& type != UniversalMaterial.END_GATEWAY.getType();
	}

}

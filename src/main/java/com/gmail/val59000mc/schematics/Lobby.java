package com.gmail.val59000mc.schematics;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public class Lobby extends Schematic {

	public java.util.concurrent.CompletableFuture<Void> buildAsync() {
		if (!com.gmail.val59000mc.utils.Scheduler.isFolia()) {
			build();
			return java.util.concurrent.CompletableFuture.completedFuture(null);
		}
		Location origin = getLocation();
		return com.gmail.val59000mc.utils.Scheduler.blocks(origin.clone().add(-10, -1, -10), origin.clone().add(10, 5, 10), block -> {
			int x = block.getX() - origin.getBlockX(), y = block.getY() - origin.getBlockY(), z = block.getZ() - origin.getBlockZ();
			block.setType(Math.abs(x) == 10 || Math.abs(z) == 10 || y == -1 || y == 5 ? Material.GLASS : Material.AIR);
		});
	}

	private static final String SCHEMATIC_NAME = "lobby";

	private int width, length, height;

	public Lobby(Location loc){
		super(SCHEMATIC_NAME, loc);

		// Dimensions for glass box
		width = 10;
		length = 10;
		height = 6;
	}

	@Override
	public void build(){
		// Paste schematic
		if (canBePasted()){
			super.build();

			if (isBuild()) {
				height = getHeight();
				length = getLength();
				width = getWidth();
				return;
			}
		}
		// Build glass box
		{
			int x = getLocation().getBlockX(), y=getLocation().getBlockY(), z=getLocation().getBlockZ();
			World world = getLocation().getWorld();
			for(int i = -10; i <= 10; i++){
				for(int j = -1; j <= 5; j++){
					for(int k = -10 ; k <= 10 ; k++){
						if(i == -10
							|| i == 10
							|| j == -1
							|| j == 5
							|| k == -10
							|| k == 10
						){
							world.getBlockAt(x+i,y+j,z+k).setType(Material.GLASS);
						}else{
							world.getBlockAt(x+i,y+j,z+k).setType(Material.AIR);
						}
					}
				}
			}
		}
	}

	public void destroyBoundingBox(){
		if (com.gmail.val59000mc.utils.Scheduler.isFolia()) {
			com.gmail.val59000mc.utils.Scheduler.blocks(getLocation().clone().add(-length, -height, -width),
				getLocation().clone().add(length, height, width), block -> block.setType(Material.AIR));
			return;
		}
		int lobbyX = getLocation().getBlockX(), lobbyY = getLocation().getBlockY(), lobbyZ = getLocation().getBlockZ();

		World world = getLocation().getWorld();
		for(int x = -length; x <= length; x++){
			for(int y = height; y >= -height; y--){
				for(int z = -width ; z <= width ; z++){
					Block block = world.getBlockAt(lobbyX+x,lobbyY+y,lobbyZ+z);
					if(!block.getType().equals(Material.AIR)){
						block.setType(Material.AIR);
					}
				}
			}
		}
	}

}

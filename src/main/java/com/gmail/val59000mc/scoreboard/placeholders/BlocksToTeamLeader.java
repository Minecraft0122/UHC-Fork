package com.gmail.val59000mc.scoreboard.placeholders;

import com.gmail.val59000mc.exceptions.UhcPlayerNotOnlineException;
import com.gmail.val59000mc.players.UhcPlayer;
import com.gmail.val59000mc.scoreboard.Placeholder;
import org.bukkit.entity.Player;

public class BlocksToTeamLeader extends Placeholder {

	public BlocksToTeamLeader(){
		super("blocksToTeamLeader");
	}

	@Override
	public String getReplacement(UhcPlayer uhcPlayer, Player player, String placeholder){
		if (uhcPlayer.getTeam().getMembers().size() == 1){
			return "0";
		}

		UhcPlayer teamMember = uhcPlayer.getTeam().getLeader();

		try {
			org.bukkit.Location location = teamMember.getPlayer().getLocation();
			if (!java.util.Objects.equals(location.getWorld(), player.getWorld())) return "?";
			int distance = (int) location.distance(player.getLocation());
			return String.valueOf(distance);
		} catch (UhcPlayerNotOnlineException ignored) {
			return "?";
		}
	}

}

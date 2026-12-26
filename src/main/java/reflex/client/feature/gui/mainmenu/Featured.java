/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.gui.mainmenu;

import java.util.List;

import net.minecraft.client.multiplayer.ServerData;

public class Featured {
    private static final String[][] SERVERS = {
            { "CrackedSMP", "java://crackedsmp.com" }
    };
    private static final String[] BLOCKED = { "bagelsmp.com" };

    public static void add(List<ServerData> servers) {
        for (String[] each : SERVERS) {
            ServerData server = new ServerData(each[0], each[1], true);
            server.isDefault = true;
            server.featured = true;
            servers.add(server);
        }
    }

    public static boolean blocks(String address) {
        String host = address.toLowerCase().trim();
        host = host.substring(host.lastIndexOf("://") < 0 ? 0 : host.lastIndexOf("://") + 3);
        host = host.split("[/:?#]", 2)[0];
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        for (String blocked : BLOCKED) {
            if (host.equals(blocked) || host.endsWith("." + blocked)) {
                return true;
            }
        }
        return false;
    }
}

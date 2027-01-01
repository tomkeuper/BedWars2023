/*
 * BedWars2023 - A bed wars mini-game.
 * Copyright (C) 2024 Tomas Keuper
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Contact e-mail: contact@fyreblox.com
 */

package com.tomkeuper.bedwars.support.adventure;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * Resolves the {@link Audience} used to send component messages.
 * <p>
 * adventure-platform-bukkit is built against Adventure 4 and only handles the
 * {@code sendMessage(Identity, Component, MessageType)} overload, which Adventure 5 removed.
 * There, {@link Audience#sendMessage(net.kyori.adventure.text.Component)} does nothing by default,
 * so its audiences silently drop every message. Only Paper ships Adventure 5 (since 26.2), and its
 * command senders are audiences themselves, so they are used directly in that case.
 */
public final class MessageAudiences implements AutoCloseable {

    private static final boolean ADVENTURE_5 = Arrays.stream(Audience.class.getMethods())
            .noneMatch(m -> m.getName().equals("sendMessage") && m.getParameterCount() == 3);

    /** Null when the server's own audiences are used. */
    private final BukkitAudiences platform;

    public MessageAudiences(@NotNull Plugin plugin) {
        this.platform = ADVENTURE_5 ? null : BukkitAudiences.create(plugin);
    }

    public @NotNull Audience player(@NotNull Player player) {
        return platform == null ? (Audience) player : platform.player(player);
    }

    public @NotNull Audience sender(@NotNull CommandSender sender) {
        return platform == null ? (Audience) sender : platform.sender(sender);
    }

    @Override
    public void close() {
        if (platform != null) platform.close();
    }
}

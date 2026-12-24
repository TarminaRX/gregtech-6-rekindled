package gregtech.machine.steam;

import gregtech.machine.MachineBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A boiler or steam engine in the inventory, with its numbers and what to watch out for. */
public final class SteamMachineItem extends BlockItem {
    public SteamMachineItem(MachineBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (getBlock() instanceof SteamBoilerBlock boiler) describe(boiler, lines);
        if (getBlock() instanceof SteamEngineBlock engine) describe(engine.createProcess(), lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    private static void describe(SteamBoilerBlock block, List<Component> lines) {
        BoilerProcess boiler = new BoilerProcess(block.output());
        lines.add(line("boiler.converts", ChatFormatting.AQUA,
                BoilerProcess.STEAM_PER_WATER, BoilerProcess.HEAT_PER_WATER));
        lines.add(line("efficiency", ChatFormatting.YELLOW, percent(boiler.efficiency())));
        lines.add(line("boiler.input", ChatFormatting.GREEN, boiler.recommendedHeat()));
        lines.add(line("boiler.heat_capacity", ChatFormatting.GREEN, boiler.capacity()));
        lines.add(line("boiler.output", ChatFormatting.RED, block.output()));
        lines.add(line("steam_capacity", ChatFormatting.RED, boiler.capacity()));
        lines.add(line("boiler.water", ChatFormatting.GOLD));
        lines.add(line("boiler.pressure", ChatFormatting.DARK_RED));
        lines.add(line("boiler.heat", ChatFormatting.DARK_RED));
        lines.add(line("boiler.chisel", ChatFormatting.DARK_GRAY));
    }

    private static void describe(EngineProcess engine, List<Component> lines) {
        lines.add(line("engine.converts", ChatFormatting.AQUA,
                EngineProcess.STEAM_PER_WATER, EngineProcess.STEAM_PER_WATER / BoilerProcess.STEAM_PER_HEAT));
        lines.add(line("efficiency", ChatFormatting.YELLOW, percent(engine.efficiency())));
        long steamAtFullEfficiency = engine.output() * BoilerProcess.STEAM_PER_HEAT;
        long steam = steamAtFullEfficiency * BoilerProcess.FULL_EFFICIENCY / engine.efficiency();
        lines.add(line("engine.input", ChatFormatting.GREEN, steam / 2, steam * 2));
        lines.add(line("steam_capacity", ChatFormatting.GREEN, engine.steamCapacity()));
        lines.add(line("engine.output", ChatFormatting.RED, engine.output() / 2, engine.output() * 2));
        lines.add(line("engine.capacity", ChatFormatting.RED, engine.capacity()));
        lines.add(line("engine.exhaust", ChatFormatting.GOLD));
    }

    private static String percent(int efficiency) {
        return String.format("%d.%02d", efficiency / 100, efficiency % 100);
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.steam." + key, values).withStyle(color);
    }
}

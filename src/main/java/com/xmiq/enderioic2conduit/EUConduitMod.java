package com.xmiq.enderioic2conduit;

import crazypants.enderio.base.material.material.Material;
import ic2.api.item.IC2Items;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

@Mod(
    modid = EUConduitMod.MODID,
    name = EUConduitMod.NAME,
    version = EUConduitMod.VERSION,
    dependencies = "required-after:enderio;required-after:enderioconduits;required-after:ic2")
@EventBusSubscriber(modid = EUConduitMod.MODID)
public class EUConduitMod {
    // Forge mod ID used in registries, resource paths, model paths, and language keys.
    public static final String MODID = "euconduitmod";
    // Human-readable mod name shown by Forge.
    public static final String NAME = "Ender IO IC2 Conduits";
    // Mod version shown by Forge.
    public static final String VERSION = "1.0";

    // Network channel used for tiny GUI-to-server packets.
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
    // Item form of the placeable EU conduit.
    public static final ItemEUConduit EU_CONDUIT_ITEM = new ItemEUConduit();
    public static final Block VOLTAGE_PANEL_BLOCK = new BlockVoltagePanel();
    public static final Item PORTABLE_VOLTAGE_PANEL = new ItemPortableVoltagePanel();
    public static final Item WIRELESS_UPGRADE = new Item()
        .setRegistryName(MODID, "wireless_upgrade")
        .setUnlocalizedName(MODID + ".wireless_upgrade")
        .setCreativeTab(net.minecraft.creativetab.CreativeTabs.MISC);
    public static final Item VOLTAGE_PANEL = new ItemBlock(VOLTAGE_PANEL_BLOCK).setRegistryName(MODID, "voltage_panel");
    public static final ItemCableEUConduit COPPER_EU_CONDUIT_ITEM = new ItemCableEUConduit(EUConduit.CableType.COPPER);
    public static final ItemCableEUConduit TIN_EU_CONDUIT_ITEM = new ItemCableEUConduit(EUConduit.CableType.TIN);
    public static final ItemCableEUConduit GOLD_EU_CONDUIT_ITEM = new ItemCableEUConduit(EUConduit.CableType.GOLD);
    public static final ItemCableEUConduit IRON_EU_CONDUIT_ITEM = new ItemCableEUConduit(EUConduit.CableType.IRON);
    // Storage upgrade that adds a BatBox-sized LV buffer.
    public static final ItemBatBoxUpgrade BATBOX_UPGRADE = new ItemBatBoxUpgrade();
    // Storage upgrade that adds a CESU-sized MV buffer.
    public static final ItemCESUUpgrade CESU_UPGRADE = new ItemCESUUpgrade();
    // Storage upgrade that adds an MFE-sized HV buffer.
    public static final ItemMFEUpgrade MFE_UPGRADE = new ItemMFEUpgrade();
    // Storage upgrade that adds an MFSU-sized EV buffer.
    public static final ItemMFSUUpgrade MFSU_UPGRADE = new ItemMFSUUpgrade();
    // Individual and combined transformer filter items used by the extract-side filter slot.
    public static final ItemLVTransformerFilter LV_TRANSFORMER_FILTER = new ItemLVTransformerFilter();
    public static final ItemMVTransformerFilter MV_TRANSFORMER_FILTER = new ItemMVTransformerFilter();
    public static final ItemHVTransformerFilter HV_TRANSFORMER_FILTER = new ItemHVTransformerFilter();
    public static final ItemEVTransformerFilter EV_TRANSFORMER_FILTER = new ItemEVTransformerFilter();
    public static final ItemLVMVTransformerFilter LV_MV_TRANSFORMER_FILTER = new ItemLVMVTransformerFilter();
    public static final ItemMVHVTransformerFilter MV_HV_TRANSFORMER_FILTER = new ItemMVHVTransformerFilter();
    public static final ItemHVEVTransformerFilter HV_EV_TRANSFORMER_FILTER = new ItemHVEVTransformerFilter();
    public static final ItemMVHVEVTransformerFilter MV_HV_EV_TRANSFORMER_FILTER = new ItemMVHVEVTransformerFilter();
    public static final ItemLVMVHVTransformerFilter LV_MV_HV_TRANSFORMER_FILTER = new ItemLVMVHVTransformerFilter();
    public static final ItemLVMVHVEVTransformerFilter LV_MV_HV_EV_TRANSFORMER_FILTER = new ItemLVMVHVEVTransformerFilter();

    /**
     * Forge pre-initialization hook; registers the conduit type and server packet handlers.
     */
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ItemEUConduit.registerConduitType();
        NETWORK.registerMessage(PacketEURedstoneMode.Handler.class, PacketEURedstoneMode.class, 0, Side.SERVER);
        NETWORK.registerMessage(PacketEURefreshPanel.Handler.class, PacketEURefreshPanel.class, 1, Side.SERVER);
        NETWORK.registerMessage(PacketVoltageReport.Handler.class, PacketVoltageReport.class, 2, Side.CLIENT);
        NETWORK.registerMessage(PacketVoltagePanelAction.Handler.class, PacketVoltagePanelAction.class, 3, Side.SERVER);
    }

    /**
     * Forge initialization hook kept for future setup; this mod currently needs no init work.
     */
    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
    }

    /**
     * Forge registry event that makes every item known to the game.
     */
    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(EU_CONDUIT_ITEM);
        event.getRegistry().register(VOLTAGE_PANEL);
        event.getRegistry().register(PORTABLE_VOLTAGE_PANEL);
        event.getRegistry().register(WIRELESS_UPGRADE);
        event.getRegistry().register(COPPER_EU_CONDUIT_ITEM);
        event.getRegistry().register(TIN_EU_CONDUIT_ITEM);
        event.getRegistry().register(GOLD_EU_CONDUIT_ITEM);
        event.getRegistry().register(IRON_EU_CONDUIT_ITEM);
        event.getRegistry().register(BATBOX_UPGRADE);
        event.getRegistry().register(CESU_UPGRADE);
        event.getRegistry().register(MFE_UPGRADE);
        event.getRegistry().register(MFSU_UPGRADE);
        event.getRegistry().register(LV_TRANSFORMER_FILTER);
        event.getRegistry().register(MV_TRANSFORMER_FILTER);
        event.getRegistry().register(HV_TRANSFORMER_FILTER);
        event.getRegistry().register(EV_TRANSFORMER_FILTER);
        event.getRegistry().register(LV_MV_TRANSFORMER_FILTER);
        event.getRegistry().register(MV_HV_TRANSFORMER_FILTER);
        event.getRegistry().register(HV_EV_TRANSFORMER_FILTER);
        event.getRegistry().register(MV_HV_EV_TRANSFORMER_FILTER);
        event.getRegistry().register(LV_MV_HV_TRANSFORMER_FILTER);
        event.getRegistry().register(LV_MV_HV_EV_TRANSFORMER_FILTER);
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(VOLTAGE_PANEL_BLOCK);
    }

    /**
     * Forge registry event that creates crafting recipes when the required IC2 items exist.
     */
    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        ItemStack circuit = IC2Items.getItem("crafting", "advanced_circuit");
        Item capacitor = Item.getByNameOrId("enderio:item_basic_capacitor");
        if (circuit != null && !circuit.isEmpty() && capacitor != null) {
            ResourceLocation name = new ResourceLocation(MODID, "voltage_panel");
            ItemStack octadic = new ItemStack(capacitor, 1,
                crazypants.enderio.base.capacitor.DefaultCapacitorData.ENDER_CAPACITOR.ordinal());
            event.getRegistry().register(new ShapelessOreRecipe(name, new ItemStack(VOLTAGE_PANEL),
                net.minecraft.init.Blocks.GLASS_PANE, Items.REDSTONE, circuit, octadic).setRegistryName(name));
        }
        ItemStack glassCable = IC2Items.getItem("cable", "type:glass,insulation:0");
        ItemStack energiumDust = IC2Items.getItem("dust", "energium");
        if (glassCable == null || glassCable.isEmpty() || energiumDust == null || energiumDust.isEmpty()) {
            return;
        }

        ResourceLocation name = new ResourceLocation(MODID, "eu_conduit");
        ShapedOreRecipe recipe = new ShapedOreRecipe(
            name,
            new ItemStack(EU_CONDUIT_ITEM, 8),
            "BBB",
            "GQG",
            "BBB",
            'B', Material.CONDUIT_BINDER.getStack(),
            'G', glassCable,
            'Q', energiumDust);
        recipe.setRegistryName(name);
        event.getRegistry().register(recipe);

        ItemStack insulatedCopperCable = IC2Items.getItem("cable", "type:copper,insulation:1");
        if (insulatedCopperCable != null && !insulatedCopperCable.isEmpty()) {
            registerCableRecipe(event, "copper_eu_conduit", COPPER_EU_CONDUIT_ITEM, insulatedCopperCable, energiumDust);
        }
        registerCableRecipe(event, "tin_eu_conduit", TIN_EU_CONDUIT_ITEM,
            IC2Items.getItem("cable", "type:tin,insulation:1"), energiumDust);
        registerCableRecipe(event, "gold_eu_conduit", GOLD_EU_CONDUIT_ITEM,
            IC2Items.getItem("cable", "type:gold,insulation:2"), energiumDust);
        registerCableRecipe(event, "iron_eu_conduit", IRON_EU_CONDUIT_ITEM,
            IC2Items.getItem("cable", "type:iron,insulation:3"), energiumDust);

        ItemStack lvTransformer = IC2Items.getItem("te", "lv_transformer");
        ItemStack batBox = IC2Items.getItem("te", "batbox");
        if (batBox != null && !batBox.isEmpty()) {
            ResourceLocation batBoxName = new ResourceLocation(MODID, "batbox_upgrade");
            ShapedOreRecipe batBoxRecipe = new ShapedOreRecipe(
                batBoxName,
                new ItemStack(BATBOX_UPGRADE),
                " P ",
                "PBP",
                " P ",
                'P', Items.PAPER,
                'B', batBox);
            batBoxRecipe.setRegistryName(batBoxName);
            event.getRegistry().register(batBoxRecipe);
        }

        ItemStack cesu = IC2Items.getItem("te", "cesu");
        if (cesu != null && !cesu.isEmpty()) {
            ResourceLocation cesuName = new ResourceLocation(MODID, "cesu_upgrade");
            ShapedOreRecipe cesuRecipe = new ShapedOreRecipe(
                cesuName,
                new ItemStack(CESU_UPGRADE),
                " P ",
                "PCP",
                " P ",
                'P', Items.PAPER,
                'C', cesu);
            cesuRecipe.setRegistryName(cesuName);
            event.getRegistry().register(cesuRecipe);
        }

        ItemStack mfe = IC2Items.getItem("te", "mfe");
        if (mfe != null && !mfe.isEmpty()) {
            ResourceLocation mfeName = new ResourceLocation(MODID, "mfe_upgrade");
            ShapedOreRecipe mfeRecipe = new ShapedOreRecipe(
                mfeName,
                new ItemStack(MFE_UPGRADE),
                " P ",
                "PMP",
                " P ",
                'P', Items.PAPER,
                'M', mfe);
            mfeRecipe.setRegistryName(mfeName);
            event.getRegistry().register(mfeRecipe);
        }

        ItemStack mfsu = IC2Items.getItem("te", "mfsu");
        if (mfsu != null && !mfsu.isEmpty()) {
            ResourceLocation mfsuName = new ResourceLocation(MODID, "mfsu_upgrade");
            ShapedOreRecipe mfsuRecipe = new ShapedOreRecipe(
                mfsuName,
                new ItemStack(MFSU_UPGRADE),
                " P ",
                "PUP",
                " P ",
                'P', Items.PAPER,
                'U', mfsu);
            mfsuRecipe.setRegistryName(mfsuName);
            event.getRegistry().register(mfsuRecipe);
        }

        if (lvTransformer != null && !lvTransformer.isEmpty()) {
            ResourceLocation filterName = new ResourceLocation(MODID, "lv_transformer_filter");
            ShapedOreRecipe filterRecipe = new ShapedOreRecipe(
                filterName,
                new ItemStack(LV_TRANSFORMER_FILTER),
                " P ",
                "PLP",
                " P ",
                'P', Items.PAPER,
                'L', lvTransformer);
            filterRecipe.setRegistryName(filterName);
            event.getRegistry().register(filterRecipe);
        }

        ItemStack mvTransformer = IC2Items.getItem("te", "mv_transformer");
        if (mvTransformer != null && !mvTransformer.isEmpty()) {
            ResourceLocation mvFilterName = new ResourceLocation(MODID, "mv_transformer_filter");
            ShapedOreRecipe mvFilterRecipe = new ShapedOreRecipe(
                mvFilterName,
                new ItemStack(MV_TRANSFORMER_FILTER),
                " P ",
                "PMP",
                " P ",
                'P', Items.PAPER,
                'M', mvTransformer);
            mvFilterRecipe.setRegistryName(mvFilterName);
            event.getRegistry().register(mvFilterRecipe);
        }

        ItemStack hvTransformer = IC2Items.getItem("te", "hv_transformer");
        if (hvTransformer != null && !hvTransformer.isEmpty()) {
            ResourceLocation hvFilterName = new ResourceLocation(MODID, "hv_transformer_filter");
            ShapedOreRecipe hvFilterRecipe = new ShapedOreRecipe(
                hvFilterName,
                new ItemStack(HV_TRANSFORMER_FILTER),
                " P ",
                "PHP",
                " P ",
                'P', Items.PAPER,
                'H', hvTransformer);
            hvFilterRecipe.setRegistryName(hvFilterName);
            event.getRegistry().register(hvFilterRecipe);
        }

        ItemStack evTransformer = IC2Items.getItem("te", "ev_transformer");
        if (evTransformer != null && !evTransformer.isEmpty()) {
            ResourceLocation evFilterName = new ResourceLocation(MODID, "ev_transformer_filter");
            ShapedOreRecipe evFilterRecipe = new ShapedOreRecipe(
                evFilterName,
                new ItemStack(EV_TRANSFORMER_FILTER),
                " P ",
                "PEP",
                " P ",
                'P', Items.PAPER,
                'E', evTransformer);
            evFilterRecipe.setRegistryName(evFilterName);
            event.getRegistry().register(evFilterRecipe);
        }

        if (lvTransformer != null && !lvTransformer.isEmpty() && mvTransformer != null && !mvTransformer.isEmpty()) {
            ResourceLocation combinedFilterName = new ResourceLocation(MODID, "lv_mv_transformer_filter");
            ShapedOreRecipe combinedFilterRecipe = new ShapedOreRecipe(
                combinedFilterName,
                new ItemStack(LV_MV_TRANSFORMER_FILTER),
                "PLP",
                "PMP",
                " P ",
                'P', Items.PAPER,
                'L', lvTransformer,
                'M', mvTransformer);
            combinedFilterRecipe.setRegistryName(combinedFilterName);
            event.getRegistry().register(combinedFilterRecipe);

            ResourceLocation shapelessCombinedFilterName = new ResourceLocation(MODID, "lv_mv_transformer_filter_shapeless");
            ShapelessOreRecipe shapelessCombinedFilterRecipe = new ShapelessOreRecipe(
                shapelessCombinedFilterName,
                new ItemStack(LV_MV_TRANSFORMER_FILTER),
                new ItemStack(LV_TRANSFORMER_FILTER),
                new ItemStack(MV_TRANSFORMER_FILTER));
            shapelessCombinedFilterRecipe.setRegistryName(shapelessCombinedFilterName);
            event.getRegistry().register(shapelessCombinedFilterRecipe);
        }

        if (mvTransformer != null && !mvTransformer.isEmpty() && hvTransformer != null && !hvTransformer.isEmpty()) {
            ResourceLocation mvHvFilterName = new ResourceLocation(MODID, "mv_hv_transformer_filter");
            ShapedOreRecipe mvHvFilterRecipe = new ShapedOreRecipe(
                mvHvFilterName,
                new ItemStack(MV_HV_TRANSFORMER_FILTER),
                "PMP",
                "PHP",
                " P ",
                'P', Items.PAPER,
                'M', mvTransformer,
                'H', hvTransformer);
            mvHvFilterRecipe.setRegistryName(mvHvFilterName);
            event.getRegistry().register(mvHvFilterRecipe);

            ResourceLocation shapelessMvHvFilterName = new ResourceLocation(MODID, "mv_hv_transformer_filter_shapeless");
            ShapelessOreRecipe shapelessMvHvFilterRecipe = new ShapelessOreRecipe(
                shapelessMvHvFilterName,
                new ItemStack(MV_HV_TRANSFORMER_FILTER),
                new ItemStack(MV_TRANSFORMER_FILTER),
                new ItemStack(HV_TRANSFORMER_FILTER));
            shapelessMvHvFilterRecipe.setRegistryName(shapelessMvHvFilterName);
            event.getRegistry().register(shapelessMvHvFilterRecipe);
        }

        if (lvTransformer != null && !lvTransformer.isEmpty() && mvTransformer != null && !mvTransformer.isEmpty()
            && hvTransformer != null && !hvTransformer.isEmpty()) {
            ResourceLocation lvMvHvFilterName = new ResourceLocation(MODID, "lv_mv_hv_transformer_filter");
            ShapedOreRecipe lvMvHvFilterRecipe = new ShapedOreRecipe(
                lvMvHvFilterName,
                new ItemStack(LV_MV_HV_TRANSFORMER_FILTER),
                "PLP",
                "PMP",
                "PHP",
                'P', Items.PAPER,
                'L', lvTransformer,
                'M', mvTransformer,
                'H', hvTransformer);
            lvMvHvFilterRecipe.setRegistryName(lvMvHvFilterName);
            event.getRegistry().register(lvMvHvFilterRecipe);

            ResourceLocation shapelessLvMvHvFilterName = new ResourceLocation(MODID, "lv_mv_hv_transformer_filter_shapeless");
            ShapelessOreRecipe shapelessLvMvHvFilterRecipe = new ShapelessOreRecipe(
                shapelessLvMvHvFilterName,
                new ItemStack(LV_MV_HV_TRANSFORMER_FILTER),
                new ItemStack(LV_TRANSFORMER_FILTER),
                new ItemStack(MV_TRANSFORMER_FILTER),
                new ItemStack(HV_TRANSFORMER_FILTER));
            shapelessLvMvHvFilterRecipe.setRegistryName(shapelessLvMvHvFilterName);
            event.getRegistry().register(shapelessLvMvHvFilterRecipe);
        }

        if (hvTransformer != null && !hvTransformer.isEmpty() && evTransformer != null && !evTransformer.isEmpty()) {
            ResourceLocation hvEvFilterName = new ResourceLocation(MODID, "hv_ev_transformer_filter");
            ShapedOreRecipe hvEvFilterRecipe = new ShapedOreRecipe(
                hvEvFilterName,
                new ItemStack(HV_EV_TRANSFORMER_FILTER),
                "PHP",
                "PEP",
                " P ",
                'P', Items.PAPER,
                'H', hvTransformer,
                'E', evTransformer);
            hvEvFilterRecipe.setRegistryName(hvEvFilterName);
            event.getRegistry().register(hvEvFilterRecipe);

            ResourceLocation shapelessHvEvFilterName = new ResourceLocation(MODID, "hv_ev_transformer_filter_shapeless");
            ShapelessOreRecipe shapelessHvEvFilterRecipe = new ShapelessOreRecipe(
                shapelessHvEvFilterName,
                new ItemStack(HV_EV_TRANSFORMER_FILTER),
                new ItemStack(HV_TRANSFORMER_FILTER),
                new ItemStack(EV_TRANSFORMER_FILTER));
            shapelessHvEvFilterRecipe.setRegistryName(shapelessHvEvFilterName);
            event.getRegistry().register(shapelessHvEvFilterRecipe);
        }

        if (mvTransformer != null && !mvTransformer.isEmpty() && hvTransformer != null && !hvTransformer.isEmpty()
            && evTransformer != null && !evTransformer.isEmpty()) {
            ResourceLocation mvHvEvFilterName = new ResourceLocation(MODID, "mv_hv_ev_transformer_filter");
            ShapedOreRecipe mvHvEvFilterRecipe = new ShapedOreRecipe(
                mvHvEvFilterName,
                new ItemStack(MV_HV_EV_TRANSFORMER_FILTER),
                "PMP",
                "PHP",
                "PEP",
                'P', Items.PAPER,
                'M', mvTransformer,
                'H', hvTransformer,
                'E', evTransformer);
            mvHvEvFilterRecipe.setRegistryName(mvHvEvFilterName);
            event.getRegistry().register(mvHvEvFilterRecipe);

            ResourceLocation shapelessMvHvEvFilterName = new ResourceLocation(MODID, "mv_hv_ev_transformer_filter_shapeless");
            ShapelessOreRecipe shapelessMvHvEvFilterRecipe = new ShapelessOreRecipe(
                shapelessMvHvEvFilterName,
                new ItemStack(MV_HV_EV_TRANSFORMER_FILTER),
                new ItemStack(MV_TRANSFORMER_FILTER),
                new ItemStack(HV_TRANSFORMER_FILTER),
                new ItemStack(EV_TRANSFORMER_FILTER));
            shapelessMvHvEvFilterRecipe.setRegistryName(shapelessMvHvEvFilterName);
            event.getRegistry().register(shapelessMvHvEvFilterRecipe);
        }

        if (lvTransformer != null && !lvTransformer.isEmpty() && mvTransformer != null && !mvTransformer.isEmpty()
            && hvTransformer != null && !hvTransformer.isEmpty() && evTransformer != null && !evTransformer.isEmpty()) {
            ResourceLocation lvMvHvEvFilterName = new ResourceLocation(MODID, "lv_mv_hv_ev_transformer_filter");
            ShapedOreRecipe lvMvHvEvFilterRecipe = new ShapedOreRecipe(
                lvMvHvEvFilterName,
                new ItemStack(LV_MV_HV_EV_TRANSFORMER_FILTER),
                "PLP",
                "PMP",
                "HEH",
                'P', Items.PAPER,
                'L', lvTransformer,
                'M', mvTransformer,
                'H', hvTransformer,
                'E', evTransformer);
            lvMvHvEvFilterRecipe.setRegistryName(lvMvHvEvFilterName);
            event.getRegistry().register(lvMvHvEvFilterRecipe);

            ResourceLocation shapelessLvMvHvEvFilterName = new ResourceLocation(MODID, "lv_mv_hv_ev_transformer_filter_shapeless");
            ShapelessOreRecipe shapelessLvMvHvEvFilterRecipe = new ShapelessOreRecipe(
                shapelessLvMvHvEvFilterName,
                new ItemStack(LV_MV_HV_EV_TRANSFORMER_FILTER),
                new ItemStack(LV_TRANSFORMER_FILTER),
                new ItemStack(MV_TRANSFORMER_FILTER),
                new ItemStack(HV_TRANSFORMER_FILTER),
                new ItemStack(EV_TRANSFORMER_FILTER));
            shapelessLvMvHvEvFilterRecipe.setRegistryName(shapelessLvMvHvEvFilterName);
            event.getRegistry().register(shapelessLvMvHvEvFilterRecipe);
        }

        registerFilterRecipe(event, "lv_plus_mv_hv", LV_MV_HV_TRANSFORMER_FILTER,
            LV_TRANSFORMER_FILTER, MV_HV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "lv_mv_plus_hv", LV_MV_HV_TRANSFORMER_FILTER,
            LV_MV_TRANSFORMER_FILTER, HV_TRANSFORMER_FILTER);

        registerFilterRecipe(event, "mv_plus_hv_ev", MV_HV_EV_TRANSFORMER_FILTER,
            MV_TRANSFORMER_FILTER, HV_EV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "mv_hv_plus_ev", MV_HV_EV_TRANSFORMER_FILTER,
            MV_HV_TRANSFORMER_FILTER, EV_TRANSFORMER_FILTER);

        registerFilterRecipe(event, "lv_mv_plus_hv_plus_ev", LV_MV_HV_EV_TRANSFORMER_FILTER,
            LV_MV_TRANSFORMER_FILTER, HV_TRANSFORMER_FILTER, EV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "lv_plus_mv_hv_plus_ev", LV_MV_HV_EV_TRANSFORMER_FILTER,
            LV_TRANSFORMER_FILTER, MV_HV_TRANSFORMER_FILTER, EV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "lv_plus_mv_plus_hv_ev", LV_MV_HV_EV_TRANSFORMER_FILTER,
            LV_TRANSFORMER_FILTER, MV_TRANSFORMER_FILTER, HV_EV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "lv_mv_plus_hv_ev", LV_MV_HV_EV_TRANSFORMER_FILTER,
            LV_MV_TRANSFORMER_FILTER, HV_EV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "lv_plus_mv_hv_ev", LV_MV_HV_EV_TRANSFORMER_FILTER,
            LV_TRANSFORMER_FILTER, MV_HV_EV_TRANSFORMER_FILTER);
        registerFilterRecipe(event, "lv_mv_hv_plus_ev", LV_MV_HV_EV_TRANSFORMER_FILTER,
            LV_MV_HV_TRANSFORMER_FILTER, EV_TRANSFORMER_FILTER);
    }

    private static void registerFilterRecipe(RegistryEvent.Register<IRecipe> event, String name, Item output,
            Item... inputs) {
        ResourceLocation recipeName = new ResourceLocation(MODID, name + "_transformer_filter");
        Object[] ingredients = new Object[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            ingredients[i] = new ItemStack(inputs[i]);
        }
        ShapelessOreRecipe recipe = new ShapelessOreRecipe(recipeName, new ItemStack(output), ingredients);
        recipe.setRegistryName(recipeName);
        event.getRegistry().register(recipe);
    }

    private static void registerCableRecipe(RegistryEvent.Register<IRecipe> event, String name, Item output,
            ItemStack cable, ItemStack energiumDust) {
        if (cable == null || cable.isEmpty()) {
            return;
        }
        ResourceLocation recipeName = new ResourceLocation(MODID, name);
        ShapedOreRecipe recipe = new ShapedOreRecipe(
            recipeName,
            new ItemStack(output, 8),
            "BBB",
            "CQC",
            "BBB",
            'B', Material.CONDUIT_BINDER.getStack(),
            'C', cable,
            'Q', energiumDust);
        recipe.setRegistryName(recipeName);
        event.getRegistry().register(recipe);
    }

    public static Item getConduitItem(EUConduit.CableType cableType) {
        switch (cableType) {
        case COPPER:
            return COPPER_EU_CONDUIT_ITEM;
        case TIN:
            return TIN_EU_CONDUIT_ITEM;
        case GOLD:
            return GOLD_EU_CONDUIT_ITEM;
        case IRON:
            return IRON_EU_CONDUIT_ITEM;
        default:
            return EU_CONDUIT_ITEM;
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void addUpgradeTooltip(ItemTooltipEvent event) {
        Item item = event.getItemStack().getItem();
        String details = null;
        if (item == BATBOX_UPGRADE) {
            details = "32 EU/t, 40,000 EU capacity";
        } else if (item == CESU_UPGRADE) {
            details = "128 EU/t, 300,000 EU capacity";
        } else if (item == MFE_UPGRADE) {
            details = "512 EU/t, 4,000,000 EU capacity";
        } else if (item == MFSU_UPGRADE) {
            details = "2,048 EU/t, 40,000,000 EU capacity";
        } else if (item == LV_TRANSFORMER_FILTER) {
            details = "Input max 128 EU/p, adapts output up to 32 EU/p";
        } else if (item == MV_TRANSFORMER_FILTER) {
            details = "Input max 512 EU/p, adapts output up to 128 EU/p";
        } else if (item == HV_TRANSFORMER_FILTER) {
            details = "Input max 512 EU/p, adapts output up to 128 EU/p";
        } else if (item == EV_TRANSFORMER_FILTER) {
            details = "Input max 2,048 EU/p, adapts output up to 512 EU/p";
        } else if (item == LV_MV_TRANSFORMER_FILTER) {
            details = "Input max 128 EU/p, adapts output up to 32 EU/p";
        } else if (item == MV_HV_TRANSFORMER_FILTER) {
            details = "Input max 512 EU/p, adapts output up to 128 EU/p";
        } else if (item == HV_EV_TRANSFORMER_FILTER) {
            details = "Input max 2,048 EU/p, adapts output up to 512 EU/p";
        } else if (item == MV_HV_EV_TRANSFORMER_FILTER) {
            details = "Input max 2,048 EU/p, adapts output up to 128 EU/p";
        } else if (item == LV_MV_HV_TRANSFORMER_FILTER) {
            details = "Input max 512 EU/p, adapts output up to 32 EU/p";
        } else if (item == LV_MV_HV_EV_TRANSFORMER_FILTER) {
            details = "Input max 2,048 EU/p, adapts output up to 32 EU/p";
        }
        if (details != null) {
            event.getToolTip().add(TextFormatting.GRAY + details);
        }
    }

    /**
     * Client-side model registry event that links each item to its inventory model JSON.
     */
    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        registerConduitModel(VOLTAGE_PANEL, "voltage_panel");
        registerConduitModel(PORTABLE_VOLTAGE_PANEL, "portable_voltage_panel");
        registerConduitModel(WIRELESS_UPGRADE, "wireless_upgrade");
        ModelLoader.setCustomModelResourceLocation(
            EU_CONDUIT_ITEM,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "eu_conduit"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            COPPER_EU_CONDUIT_ITEM,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "copper_eu_conduit"), "inventory"));
        registerConduitModel(TIN_EU_CONDUIT_ITEM, "tin_eu_conduit");
        registerConduitModel(GOLD_EU_CONDUIT_ITEM, "gold_eu_conduit");
        registerConduitModel(IRON_EU_CONDUIT_ITEM, "iron_eu_conduit");
        ModelLoader.setCustomModelResourceLocation(
            BATBOX_UPGRADE,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "batbox_upgrade"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            CESU_UPGRADE,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "cesu_upgrade"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            MFE_UPGRADE,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "mfe_upgrade"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            MFSU_UPGRADE,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "mfsu_upgrade"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            LV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "lv_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            MV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "mv_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            HV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "hv_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            EV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "ev_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            LV_MV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "lv_mv_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            MV_HV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "mv_hv_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            HV_EV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "hv_ev_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            MV_HV_EV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "mv_hv_ev_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            LV_MV_HV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "lv_mv_hv_transformer_filter"), "inventory"));
        ModelLoader.setCustomModelResourceLocation(
            LV_MV_HV_EV_TRANSFORMER_FILTER,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, "lv_mv_hv_ev_transformer_filter"), "inventory"));
    }

    @SideOnly(Side.CLIENT)
    private static void registerConduitModel(Item item, String name) {
        ModelLoader.setCustomModelResourceLocation(
            item,
            0,
            new ModelResourceLocation(new ResourceLocation(MODID, name), "inventory"));
    }
}

package com.xmiq.enderioic2conduit;

import crazypants.enderio.base.conduit.IConduitBundle;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.entity.player.EntityPlayerMP;

public class BlockVoltagePanel extends BlockHorizontal {
    private static final AxisAlignedBB NORTH_BOX = new AxisAlignedBB(0, 0, 0.8125, 1, 1, 1);
    private static final AxisAlignedBB SOUTH_BOX = new AxisAlignedBB(0, 0, 0, 1, 1, 0.1875);
    private static final AxisAlignedBB WEST_BOX = new AxisAlignedBB(0.8125, 0, 0, 1, 1, 1);
    private static final AxisAlignedBB EAST_BOX = new AxisAlignedBB(0, 0, 0, 0.1875, 1, 1);

    public BlockVoltagePanel() {
        super(Material.IRON);
        setRegistryName(EUConduitMod.MODID, "voltage_panel");
        setUnlocalizedName(EUConduitMod.MODID + ".voltage_panel");
        setCreativeTab(CreativeTabs.MISC);
        setHardness(2F);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (player instanceof EntityPlayerMP) {
            PacketVoltageReport.send((EntityPlayerMP) player, pos, false, false);
        }
        return true;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face, float hitX, float hitY,
            float hitZ, int meta, net.minecraft.entity.EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex();
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        switch (state.getValue(FACING)) {
        case SOUTH: return SOUTH_BOX;
        case WEST: return WEST_BOX;
        case EAST: return EAST_BOX;
        default: return NORTH_BOX;
        }
    }

    static EUConduit findConduit(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof IConduitBundle) {
            IEUConduit conduit = ((IConduitBundle) tile).getConduit(IEUConduit.class);
            if (conduit instanceof EUConduit) {
                return (EUConduit) conduit;
            }
        }
        return null;
    }

    static BlockPos getConduitPosition(IBlockState state, BlockPos panel) {
        return panel.offset(state.getValue(FACING).getOpposite());
    }
}

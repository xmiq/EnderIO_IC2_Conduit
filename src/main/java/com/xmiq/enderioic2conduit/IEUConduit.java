package com.xmiq.enderioic2conduit;

import crazypants.enderio.base.conduit.IClientConduit;
import crazypants.enderio.base.conduit.IServerConduit;
import ic2.api.energy.tile.IEnergyConductor;

public interface IEUConduit extends IEnergyConductor, IServerConduit, IClientConduit {
}

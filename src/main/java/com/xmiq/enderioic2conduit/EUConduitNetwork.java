package com.xmiq.enderioic2conduit;

import crazypants.enderio.conduits.conduit.AbstractConduitNetwork;

public class EUConduitNetwork extends AbstractConduitNetwork<IEUConduit, EUConduit> {

    public EUConduitNetwork() {
        super(EUConduit.class, IEUConduit.class);
    }
}

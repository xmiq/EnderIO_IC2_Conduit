package com.xmiq.enderioic2conduit;

import java.util.ArrayList;
import java.util.List;

import crazypants.enderio.conduits.conduit.AbstractConduitNetwork;

public class EUConduitNetwork extends AbstractConduitNetwork<IEUConduit, EUConduit> {

    private long lastUnbufferedTransferTick = Long.MIN_VALUE;
    private long nativeDemandTick = Long.MIN_VALUE;
    private double nativeDemand;
    private long sourceInfoTick = Long.MIN_VALUE;
    private EUConduit.SourceInfo sourceInfo;
    private long chargingSourcesTick = Long.MIN_VALUE;
    private final List<EUConduit.ChargingSource> chargingSources = new ArrayList<>();
    private long unbufferedSinksTick = Long.MIN_VALUE;
    private final List<EUConduit.UnbufferedSink> unbufferedSinks = new ArrayList<>();

    public EUConduitNetwork() {
        super(EUConduit.class, IEUConduit.class);
    }

    /**
     * Allows one conduit to perform the shared source-to-sink pass each world tick.
     */
    boolean claimUnbufferedTransfer(long worldTick) {
        if (lastUnbufferedTransferTick == worldTick) {
            return false;
        }
        lastUnbufferedTransferTick = worldTick;
        return true;
    }

    double getNativeDemand(long worldTick) {
        if (nativeDemandTick != worldTick) {
            nativeDemand = 0D;
            for (EUConduit conduit : getConduits()) {
                nativeDemand += conduit.getLocalNativeDemand();
            }
            nativeDemandTick = worldTick;
        }
        return nativeDemand;
    }

    EUConduit.SourceInfo getSourceInfoForTick(long worldTick, EUConduit conduit) {
        if (sourceInfo == null || sourceInfoTick != worldTick) {
            sourceInfo = conduit.getNetworkSourceInfo();
            sourceInfoTick = worldTick;
        }
        return sourceInfo;
    }

    List<EUConduit.ChargingSource> getChargingSources(long worldTick) {
        if (chargingSourcesTick != worldTick) {
            chargingSources.clear();
            for (EUConduit conduit : getConduits()) {
                conduit.collectChargingSources(chargingSources);
            }
            chargingSourcesTick = worldTick;
        }
        return chargingSources;
    }

    List<EUConduit.UnbufferedSink> getUnbufferedSinks(long worldTick) {
        if (unbufferedSinksTick != worldTick) {
            unbufferedSinks.clear();
            for (EUConduit conduit : getConduits()) {
                conduit.collectUnbufferedSinks(unbufferedSinks);
            }
            unbufferedSinksTick = worldTick;
        }
        return unbufferedSinks;
    }
}

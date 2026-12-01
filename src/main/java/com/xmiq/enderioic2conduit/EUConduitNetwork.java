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
    private long sourcesTick = Long.MIN_VALUE;
    private final List<EUConduit.SourceConnection> sources = new ArrayList<>();
    private long bufferConduitsTick = Long.MIN_VALUE;
    private final List<EUConduit> bufferConduits = new ArrayList<>();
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
        if (sourceInfoTick != worldTick) {
            sourceInfo = conduit.getNetworkSourceInfo(getSources(worldTick));
            sourceInfoTick = worldTick;
        }
        return sourceInfo;
    }

    List<EUConduit.SourceConnection> getSources(long worldTick) {
        if (sourcesTick != worldTick) {
            sources.clear();
            for (EUConduit conduit : getConduits()) {
                conduit.collectSources(sources);
            }
            sourcesTick = worldTick;
        }
        return sources;
    }

    List<EUConduit> getBufferConduits(long worldTick) {
        if (bufferConduitsTick != worldTick) {
            bufferConduits.clear();
            for (EUConduit conduit : getConduits()) {
                if (conduit.hasStorageUpgrade()) {
                    bufferConduits.add(conduit);
                }
            }
            bufferConduitsTick = worldTick;
        }
        return bufferConduits;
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

    void invalidateStorageCaches() {
        bufferConduitsTick = Long.MIN_VALUE;
        unbufferedSinksTick = Long.MIN_VALUE;
        nativeDemandTick = Long.MIN_VALUE;
    }

    void invalidateConnections() {
        sourcesTick = Long.MIN_VALUE;
        sourceInfoTick = Long.MIN_VALUE;
        invalidateStorageCaches();
    }
}

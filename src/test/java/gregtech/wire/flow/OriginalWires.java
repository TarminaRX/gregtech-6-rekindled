package gregtech.wire.flow;

import java.util.HashSet;
import java.util.Set;

/**
 * The original's own way to send current, as a yardstick for {@link WireRoute}: {@code transferElectricity} and
 * {@code addToEnergyTransferred} of MultiTileEntityWireElectric, line by line.
 */
final class OriginalWires {
    /** Sees the world like the original does. */
    interface World {
        /** A {@link Wire}, a {@link Machine} or null. */
        Object at(Wire wire, int side);
    }

    interface Machine {
        long doEnergyInjection(int side, long voltage, long amperage);
    }

    static final class Wire {
        final World world;
        final long mLoss;
        final long mVoltage;
        final long mAmperage;
        final boolean[] connected = new boolean[6];
        long mTimer = 1;
        long mTransferredAmperes;
        long mTransferredWattage;
        long mWattageLast;
        int mBurnCounter;
        boolean burnt;

        Wire(World world, long voltage, long amperage, long loss) {
            this.world = world;
            mVoltage = voltage;
            mAmperage = amperage;
            mLoss = loss;
        }

        void onTick() {
            mTimer++;
            if (mBurnCounter >= 16) {
                burnt = true;
            } else {
                if (mTimer % 512 == 2 && mBurnCounter > 0) mBurnCounter--;
                mWattageLast = mTransferredWattage;
                mTransferredWattage = 0;
                mTransferredAmperes = 0;
            }
        }

        long doEnergyInjection(int side, long voltage, long amperage) {
            Set<Object> passed = new HashSet<>();
            passed.add(this);
            return connected[side] ? transferElectricity(side, voltage, amperage, passed) : 0;
        }

        private long transferElectricity(int aSide, long aVoltage, long aAmperage, Set<Object> aAlreadyPassed) {
            if (mTimer < 1 || Math.abs(aVoltage) <= mLoss) return 0;
            if (aVoltage > 0) aVoltage -= mLoss; else aVoltage += mLoss;
            long rUsedAmperes = 0;
            for (int tSide = 0; tSide < 6; tSide++) if (tSide != aSide && connected[tSide]) {
                if (aAmperage <= rUsedAmperes) break;
                Object tDelegator = world.at(this, tSide);
                if (tDelegator != null && aAlreadyPassed.add(tDelegator)) {
                    int opposite = tSide ^ 1;
                    if (tDelegator instanceof Wire wire) {
                        if (wire.connected[opposite]) {
                            rUsedAmperes += wire.transferElectricity(opposite, aVoltage, aAmperage - rUsedAmperes, aAlreadyPassed);
                        }
                    } else {
                        rUsedAmperes += ((Machine) tDelegator).doEnergyInjection(opposite, aVoltage, aAmperage - rUsedAmperes);
                    }
                }
            }
            return rUsedAmperes > 0 ? addToEnergyTransferred(aVoltage, rUsedAmperes) ? rUsedAmperes : aAmperage : 0;
        }

        private boolean addToEnergyTransferred(long aVoltage, long aAmperage) {
            mTransferredAmperes += aAmperage;
            mTransferredWattage += Math.abs(aVoltage * aAmperage);
            if (Math.abs(aVoltage) > mVoltage || mTransferredAmperes > mAmperage) {
                if (mBurnCounter < 16) mBurnCounter++;
                return false;
            }
            return true;
        }
    }
}

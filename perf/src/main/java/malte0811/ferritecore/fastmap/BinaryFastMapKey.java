package malte0811.ferritecore.fastmap;

import com.google.common.base.Preconditions;

import net.minecraft.util.MathHelper;

public final class BinaryFastMapKey implements FastMapKey {
    private final int numValues;
    private final byte firstBitInValue;
    private final byte firstBitAfterValue;

    public BinaryFastMapKey(int numValues, byte firstBitInValue, byte firstBitAfterValue) {
        this.numValues = numValues;
        this.firstBitInValue = firstBitInValue;
        this.firstBitAfterValue = firstBitAfterValue;
    }

    public static BinaryFastMapKey create(int mapFactor, int numValues) {
        Preconditions.checkArgument(mapFactor > 0 && (mapFactor & mapFactor - 1) == 0);
        final int addedFactor = MathHelper.roundUpToPowerOfTwo(numValues);
        Preconditions.checkState(numValues <= addedFactor);
        Preconditions.checkState(addedFactor < 2 * numValues);
        final int setBitInBaseFactor = Integer.numberOfTrailingZeros(mapFactor);
        final int setBitInAddedFactor = Integer.numberOfTrailingZeros(addedFactor);
        Preconditions.checkState(setBitInBaseFactor + setBitInAddedFactor <= 31);
        return new BinaryFastMapKey(
                numValues, (byte) setBitInBaseFactor, (byte) (setBitInBaseFactor + setBitInAddedFactor)
        );
    }

    @Override
    public int replaceIn(int mapIndex, int valueIndex) {
        if (valueIndex >= numValues) {
            return -1;
        }
        final int keepMask = ~lowestNBits(firstBitAfterValue) | lowestNBits(firstBitInValue);
        return (keepMask & mapIndex) | toPartialMapIndex(valueIndex);
    }

    @Override
    public int toPartialMapIndex(int internalIndex) {
        return internalIndex << firstBitInValue;
    }

    @Override
    public int getFactorToNext() {
        return 1 << (firstBitAfterValue - firstBitInValue);
    }

    @Override
    public int getIndexIn(int mapIndex) {
        return (mapIndex >> firstBitInValue) & lowestNBits((byte) (firstBitAfterValue - firstBitInValue));
    }

    private static int lowestNBits(byte n) {
        if (n >= Integer.SIZE) {
            return -1;
        } else {
            return (1 << n) - 1;
        }
    }
}

package malte0811.ferritecore.fastmap;

public final class CompactFastMapKey implements FastMapKey {
    private final int mapFactor;
    private final int numValues;

    public CompactFastMapKey(int mapFactor, int numValues) {
        this.mapFactor = mapFactor;
        this.numValues = numValues;
    }

    @Override
    public int replaceIn(int mapIndex, int valueIndex) {
        if (valueIndex >= numValues) {
            return -1;
        }
        final int lowerData = mapIndex % mapFactor;
        final int upperFactor = mapFactor * numValues;
        final int upperData = mapIndex - mapIndex % upperFactor;
        return lowerData + toPartialMapIndex(valueIndex) + upperData;
    }

    @Override
    public int toPartialMapIndex(int internalIndex) {
        return mapFactor * internalIndex;
    }

    @Override
    public int getFactorToNext() {
        return numValues;
    }

    @Override
    public int getIndexIn(int mapIndex) {
        return (mapIndex / mapFactor) % numValues;
    }
}

package malte0811.ferritecore.fastmap;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import net.minecraft.block.properties.IProperty;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

public class FastMap<Value> {
    private final IProperty[] properties;
    private final PropertyValues[] values;
    private final FastMapKey[] keys;
    private final Object[] valueMatrix;

    public FastMap(Collection<IProperty> propertiesIn, boolean compact) {
        this.properties = propertiesIn.toArray(new IProperty[0]);
        this.values = new PropertyValues[this.properties.length];
        this.keys = new FastMapKey[this.properties.length];
        int factorUpTo = 1;
        for (int propIndex = 0; propIndex < this.properties.length; ++propIndex) {
            PropertyValues possible = PropertyValues.of(this.properties[propIndex]);
            this.values[propIndex] = possible;
            FastMapKey nextKey;
            if (compact) {
                nextKey = new CompactFastMapKey(factorUpTo, possible.size());
            } else {
                nextKey = BinaryFastMapKey.create(factorUpTo, possible.size());
            }
            this.keys[propIndex] = nextKey;
            factorUpTo *= nextKey.getFactorToNext();
        }
        this.valueMatrix = new Object[factorUpTo];
    }

    @SuppressWarnings("unchecked")
    public Value with(int oldIndex, int propertyIndex, int valueIndex) {
        int newIndex = keys[propertyIndex].replaceIn(oldIndex, valueIndex);
        if (newIndex < 0 || valueMatrix[newIndex] == null) {
            throw new RuntimeException(
                    "Invalid access to FastMap: Replacing " + propertyIndex + " to " + valueIndex + " in " + oldIndex +
                            " with properties " + Arrays.toString(this.properties)
            );
        }
        return (Value) valueMatrix[newIndex];
    }

    public int getIndexOf(Value state, PropertyValueGetter<Value> getValue) {
        int id = 0;
        for (int i = 0; i < this.properties.length; ++i) {
            int valueIndex = this.values[i].indexOf(getValue.getValue(state, this.properties[i]));
            id += keys[i].toPartialMapIndex(valueIndex);
        }
        return id;
    }

    public int insertAtIndex(Value state, PropertyValueGetter<Value> getValue) {
        final int index = getIndexOf(state, getValue);
        Preconditions.checkState(this.valueMatrix[index] == null);
        this.valueMatrix[index] = state;
        return index;
    }

    public int getPropertyIndex(IProperty property) {
        for (int i = 0; i < this.properties.length; ++i) {
            if (this.properties[i] == property) {
                return i;
            }
        }
        for (int i = 0; i < this.properties.length; ++i) {
            if (this.properties[i].equals(property)) {
                return i;
            }
        }
        return -1;
    }

    public int getValueIndex(int stateIndex, int propertyIndex) {
        return this.keys[propertyIndex].getIndexIn(stateIndex);
    }

    public Comparable getPropertyValue(int stateIndex, int propertyIndex) {
        return this.values[propertyIndex].get(this.getValueIndex(stateIndex, propertyIndex));
    }

    public int getInternalIndex(int propertyIndex, Comparable value) {
        return this.values[propertyIndex].indexOf(value);
    }

    public IProperty[] getProperties() {
        return properties;
    }

    public interface PropertyValueGetter<Owner> {
        Comparable getValue(Owner state, IProperty property);
    }

    private static final class PropertyValues {
        private final List<Comparable> list;
        private int[] table;

        private PropertyValues(List<Comparable> list) {
            this.list = list;
            int size = 0;
            for (Comparable value : list) {
                int slot = slot(value);
                if (slot < 0 || slot > 255) {
                    return;
                }
                size = Math.max(size, slot + 1);
            }
            this.table = new int[size];
            Arrays.fill(this.table, -1);
            for (int i = 0; i < list.size(); ++i) {
                this.table[slot(list.get(i))] = i;
            }
        }

        static PropertyValues of(IProperty property) {
            return new PropertyValues(ImmutableList.copyOf((Collection<Comparable>) property.getAllowedValues()));
        }

        int size() {
            return this.list.size();
        }

        Comparable get(int index) {
            return this.list.get(index);
        }

        int indexOf(Comparable value) {
            if (this.table != null) {
                int slot = slot(value);
                int index = slot >= 0 && slot < this.table.length ? this.table[slot] : -1;
                return index >= 0 && this.list.get(index).equals(value) ? index : -1;
            }
            return this.list.indexOf(value);
        }

        private static int slot(Comparable value) {
            if (value instanceof Boolean) {
                return ((Boolean) value).booleanValue() ? 1 : 0;
            } else if (value instanceof Integer) {
                return ((Integer) value).intValue();
            } else if (value instanceof Enum) {
                return ((Enum) value).ordinal();
            }
            return -1;
        }
    }
}

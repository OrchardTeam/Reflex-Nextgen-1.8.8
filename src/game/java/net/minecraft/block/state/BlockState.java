package net.minecraft.block.state;

import malte0811.ferritecore.fastmap.FastMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.common.base.Function;
import com.google.common.base.Joiner;
import com.google.common.base.Objects;
import com.google.common.collect.HashBasedTable;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.util.Cartesian;
import net.minecraft.util.MapPopulator;

/**+
 * This portion of EaglercraftX contains deobfuscated Minecraft 1.8 source code.
 * 
 * Minecraft 1.8.8 bytecode is (c) 2015 Mojang AB. "Do not distribute!"
 * Mod Coder Pack v9.18 deobfuscation configs are (c) Copyright by the MCP Team
 * 
 * EaglercraftX 1.8 patch files (c) 2022-2025 lax1dude, ayunami2000. All Rights Reserved.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * 
 */
public class BlockState {
	private static final Joiner COMMA_JOINER = Joiner.on(", ");
	private static final Function<IProperty, String> GET_NAME_FUNC = new Function<IProperty, String>() {
		public String apply(IProperty iproperty) {
			return iproperty == null ? "<NULL>" : iproperty.getName();
		}
	};
	private final Block block;
	private final ImmutableList<IProperty> properties;
	private final ImmutableList<IBlockState> validStates;

	public BlockState(Block blockIn, IProperty... properties) {
		this.block = blockIn;
		Arrays.sort(properties, new Comparator<IProperty>() {
			public int compare(IProperty iproperty, IProperty iproperty1) {
				return iproperty.getName().compareTo(iproperty1.getName());
			}
		});
		this.properties = ImmutableList.copyOf(properties);
		ArrayList<BlockState.StateImplementation> arraylist = Lists.newArrayList();

		for (List list : Cartesian.cartesianProduct(this.getAllowedValues())) {
			Map map = MapPopulator.createMap(this.properties, list);
			BlockState.StateImplementation blockstate$stateimplementation = new BlockState.StateImplementation(blockIn,
					ImmutableMap.copyOf(map));
			arraylist.add(blockstate$stateimplementation);
		}

		FastMap<IBlockState> stateMap = new FastMap<>(this.properties, false);
		for (BlockState.StateImplementation blockstate$stateimplementation1 : arraylist) {
			blockstate$stateimplementation1.setStateMap(stateMap, stateMap.insertAtIndex(blockstate$stateimplementation1,
					(state, property) -> (Comparable) state.getProperties().get(property)));
		}

		this.validStates = ImmutableList.copyOf(arraylist);
	}

	public ImmutableList<IBlockState> getValidStates() {
		return this.validStates;
	}

	private List<Iterable<Comparable>> getAllowedValues() {
		ArrayList arraylist = Lists.newArrayList();

		for (int i = 0; i < this.properties.size(); ++i) {
			arraylist.add(((IProperty) this.properties.get(i)).getAllowedValues());
		}

		return arraylist;
	}

	public IBlockState getBaseState() {
		return (IBlockState) this.validStates.get(0);
	}

	public Block getBlock() {
		return this.block;
	}

	public Collection<IProperty> getProperties() {
		return this.properties;
	}

	public String toString() {
		return Objects.toStringHelper(this).add("block", Block.blockRegistry.getNameForObject(this.block))
				.add("properties", Iterables.transform(this.properties, GET_NAME_FUNC)).toString();
	}

	static class StateImplementation extends BlockStateBase {
		private final Block block;
		private final ImmutableMap<IProperty, Comparable> properties;
		private FastMap<IBlockState> globalTable;
		private int globalTableIndex;

		private StateImplementation(Block blockIn, ImmutableMap<IProperty, Comparable> propertiesIn) {
			this.block = blockIn;
			this.properties = propertiesIn;
		}

		public Collection<IProperty> getPropertyNames() {
			return Collections.unmodifiableCollection(this.properties.keySet());
		}

		public <T extends Comparable<T>> T getValue(IProperty<T> iproperty) {
			int index = this.globalTable.getPropertyIndex(iproperty);
			if (index < 0) {
				throw new IllegalArgumentException(
						"Cannot get property " + iproperty + " as it does not exist in " + this.block.getBlockState());
			} else {
				return (T) this.globalTable.getPropertyValue(this.globalTableIndex, index);
			}
		}

		public <T extends Comparable<T>, V extends T> IBlockState withProperty(IProperty<T> iproperty, V comparable) {
			int index = this.globalTable.getPropertyIndex(iproperty);
			if (index < 0) {
				throw new IllegalArgumentException(
						"Cannot set property " + iproperty + " as it does not exist in " + this.block.getBlockState());
			}
			int value = this.globalTable.getInternalIndex(index, comparable);
			if (value < 0) {
				throw new IllegalArgumentException(
						"Cannot set property " + iproperty + " to " + comparable + " on block "
								+ Block.blockRegistry.getNameForObject(this.block) + ", it is not an allowed value");
			} else {
				return this.globalTable.with(this.globalTableIndex, index, value);
			}
		}

		public ImmutableMap<IProperty, Comparable> getProperties() {
			return this.properties;
		}

		public Block getBlock() {
			return this.block;
		}

		public boolean equals(Object object) {
			return this == object;
		}

		public int hashCode() {
			return this.properties.hashCode();
		}

		public void setStateMap(FastMap<IBlockState> stateMap, int tableIndex) {
			this.globalTable = stateMap;
			this.globalTableIndex = tableIndex;
		}
	}
}
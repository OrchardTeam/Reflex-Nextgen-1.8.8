package net.minecraft.nbt;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

public class NBTTagLongArray extends NBTBase {
	private long[] data;

	NBTTagLongArray() {
	}

	public NBTTagLongArray(long[] data) {
		this.data = data;
	}

	void write(DataOutput parDataOutput) throws IOException {
		parDataOutput.writeInt(this.data.length);

		for (int i = 0; i < this.data.length; ++i) {
			parDataOutput.writeLong(this.data[i]);
		}

	}

	void read(DataInput parDataInput, int parInt1, NBTSizeTracker parNBTSizeTracker) throws IOException {
		parNBTSizeTracker.read(192L);
		int i = parDataInput.readInt();
		parNBTSizeTracker.read((long) (64 * i));
		this.data = new long[i];

		for (int j = 0; j < i; ++j) {
			this.data[j] = parDataInput.readLong();
		}

	}

	public byte getId() {
		return (byte) 12;
	}

	public String toString() {
		String s = "[";

		for (int i = 0; i < this.data.length; ++i) {
			s = s + this.data[i] + ",";
		}

		return s + "]";
	}

	public NBTBase copy() {
		long[] copy = new long[this.data.length];
		System.arraycopy(this.data, 0, copy, 0, this.data.length);
		return new NBTTagLongArray(copy);
	}

	public boolean equals(Object object) {
		return super.equals(object) ? Arrays.equals(this.data, ((NBTTagLongArray) object).data) : false;
	}

	public int hashCode() {
		return super.hashCode() ^ Arrays.hashCode(this.data);
	}

	public long[] getArray() {
		return this.data;
	}
}
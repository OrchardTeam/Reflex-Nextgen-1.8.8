package traben.entity_model_features.models.parts;

import java.util.List;

public abstract class EMFModelPart {
    public static final int X = 0;
    public static final int Y = 1;
    public static final int Z = 2;
    public static final int RX = 3;
    public static final int RY = 4;
    public static final int RZ = 5;
    public static final int SX = 6;
    public static final int SY = 7;
    public static final int SZ = 8;
    public static final int VISIBLE = 9;
    public static final int VISIBLE_BOXES = 10;

    public final String name;
    public final EMFModelPartRoot root;
    public float xScale = 1;
    public float yScale = 1;
    public float zScale = 1;
    public boolean visible = true;
    public boolean boxes = true;

    protected EMFModelPart(String name, EMFModelPartRoot root) {
        this.name = name;
        this.root = root;
    }

    public static int variable(String name) {
        switch (name) {
        case "tx":
            return X;
        case "ty":
            return Y;
        case "tz":
            return Z;
        case "rx":
            return RX;
        case "ry":
            return RY;
        case "rz":
            return RZ;
        case "sx":
            return SX;
        case "sy":
            return SY;
        case "sz":
            return SZ;
        case "visible":
            return VISIBLE;
        case "visible_boxes":
            return VISIBLE_BOXES;
        default:
            return -1;
        }
    }

    protected abstract float pose(int index);

    protected abstract void pose(int index, float value);

    public abstract List<EMFModelPartCustom> custom();

    public float getValue(int variable) {
        switch (variable) {
        case SX:
            return xScale;
        case SY:
            return yScale;
        case SZ:
            return zScale;
        case VISIBLE:
            return visible ? 1 : 0;
        case VISIBLE_BOXES:
            return boxes ? 1 : 0;
        default:
            return pose(variable);
        }
    }

    public void setValue(int variable, float value) {
        if (Float.isNaN(value)) {
            return;
        }
        switch (variable) {
        case SX:
            xScale = value;
            break;
        case SY:
            yScale = value;
            break;
        case SZ:
            zScale = value;
            break;
        case VISIBLE:
            visible = value != 0;
            break;
        case VISIBLE_BOXES:
            boxes = value != 0;
            break;
        default:
            pose(variable, value);
        }
    }

    public EMFModelPartCustom find(String id) {
        for (EMFModelPartCustom child : custom()) {
            if (child.name.equals(id)) {
                return child;
            }
        }
        for (EMFModelPartCustom child : custom()) {
            EMFModelPartCustom found = child.find(id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}

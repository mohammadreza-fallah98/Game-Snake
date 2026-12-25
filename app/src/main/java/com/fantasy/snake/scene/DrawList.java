package com.fantasy.snake.scene;

import java.util.ArrayList;

/** فهرست اشیای یک فریم؛ آیتم‌ها بازاستفاده می‌شوند تا هر فریم حافظه‌ی تازه گرفته نشود. */
public final class DrawList {
    public static final class Item {
        public MeshId mesh;
        public final float[] model = new float[16];
        public float red;
        public float green;
        public float blue;
        /** در لیست اشیای توپر: نور خودی؛ در لیست‌های شفاف: شفافیت. */
        public float amount;

        public Item color(float r, float g, float b) {
            red = r;
            green = g;
            blue = b;
            return this;
        }

        public Item amount(float value) {
            amount = value;
            return this;
        }
    }

    private final ArrayList<Item> pool = new ArrayList<>();
    private int size;

    public void clear() {
        size = 0;
    }

    public Item add(MeshId mesh, float x, float y, float z, float yaw, float scale) {
        return add(mesh, x, y, z, yaw, scale, scale, scale);
    }

    public Item add(MeshId mesh, float x, float y, float z, float yaw, float sx, float sy, float sz) {
        if (size == pool.size()) pool.add(new Item());
        Item item = pool.get(size++);
        item.mesh = mesh;
        item.red = 1f;
        item.green = 1f;
        item.blue = 1f;
        item.amount = 0f;
        Mat4.model(item.model, x, y, z, yaw, sx, sy, sz);
        return item;
    }

    public int size() {
        return size;
    }

    public Item get(int index) {
        return pool.get(index);
    }
}

package com.novaxr.core;

/** Vetor 3D imutável. */
public final class V3 {
    public final float x, y, z;
    public V3(float x, float y, float z) { this.x = x; this.y = y; this.z = z; }
    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
    public V3 mul(float s) { return new V3(x * s, y * s, z * s); }
    public float len() { return (float) Math.sqrt(x * x + y * y + z * z); }
    public float dist(V3 o) { return sub(o).len(); }
    public V3 norm() { float l = len(); return l < 1e-6f ? this : mul(1 / l); }
    public V3 cross(V3 o) { return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x); }
}

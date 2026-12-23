package dev.pixelshop;

final class Compat {
    static int clamp(int v,int a,int b){return Math.max(a,Math.min(v,b));}
    static long clamp(long v,long a,long b){return Math.max(a,Math.min(v,b));}
    static double clamp(double v,double a,double b){return Math.max(a,Math.min(v,b));}
    static int ceilDiv(int a,int b){return -Math.floorDiv(-a,b);}
    static long ceilDiv(long a,int b){return -Math.floorDiv(-a,b);}
}

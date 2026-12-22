package dev.pixelshop;

final class Effects {
    static final String[] names={"Filter intensity","Color mask radius","Red","Green","Blue","Luminance minimum","Luminance maximum","Clipping warnings","Bloom","Chromatic aberration","Film scratches","Dust","Halation","Lens distortion","Sharpening","Depth of field","Focus distance","Dithering","Duotone","Shadow hue","Highlight hue","Split preview","Letterbox"};
    static final int[] defaults={100,0,255,0,0,0,100,0,0,0,0,0,0,0,0,0,8,0,0,230,40,0,0,0};
    static int max(int i) { return switch(i) {case 2,3,4 -> 255; case 7 -> 1; case 19,20 -> 360; default -> 100;}; }
    static int[] read(com.google.gson.JsonElement data) {
        int[] result=defaults.clone();
        var a=data.getAsJsonArray();
        for(int i=0;i<Math.min(names.length,a.size());i++) result[i]=Math.clamp(a.get(i).getAsInt(),0,max(i));
        return result;
    }
}

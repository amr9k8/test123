package com.jhlabs.image;

public class PremultiplyFilter extends PointFilter {
   @Override
   public int filterRGB(int x, int y, int rgb) {
      int a = rgb >> 24 & 0xFF;
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      float f = a * 0.003921569F;
      r = (int)(r * f);
      g = (int)(g * f);
      b = (int)(b * f);
      return a << 24 | r << 16 | g << 8 | b;
   }

   @Override
   public String toString() {
      return "Alpha/Premultiply";
   }
}

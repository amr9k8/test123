package com.jhlabs.image;

public class UnpremultiplyFilter extends PointFilter {
   @Override
   public int filterRGB(int x, int y, int rgb) {
      int a = rgb >> 24 & 0xFF;
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      if (a != 0 && a != 255) {
         float f = 255.0F / a;
         r = (int)(r * f);
         g = (int)(g * f);
         b = (int)(b * f);
         if (r > 255) {
            r = 255;
         }

         if (g > 255) {
            g = 255;
         }

         if (b > 255) {
            b = 255;
         }

         return a << 24 | r << 16 | g << 8 | b;
      } else {
         return rgb;
      }
   }

   @Override
   public String toString() {
      return "Alpha/Unpremultiply";
   }
}

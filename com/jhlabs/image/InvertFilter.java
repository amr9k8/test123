package com.jhlabs.image;

public class InvertFilter extends PointFilter {
   public InvertFilter() {
      this.canFilterIndexColorModel = true;
   }

   @Override
   public int filterRGB(int x, int y, int rgb) {
      int a = rgb & 0xFF000000;
      return a | ~rgb & 16777215;
   }

   @Override
   public String toString() {
      return "Colors/Invert";
   }
}

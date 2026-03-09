package com.jhlabs.image;

public class InvertAlphaFilter extends PointFilter {
   public InvertAlphaFilter() {
      this.canFilterIndexColorModel = true;
   }

   @Override
   public int filterRGB(int x, int y, int rgb) {
      return rgb ^ -16777216;
   }

   @Override
   public String toString() {
      return "Alpha/Invert";
   }
}

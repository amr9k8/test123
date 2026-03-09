package com.jhlabs.image;

public class JavaLnFFilter extends PointFilter {
   @Override
   public int filterRGB(int x, int y, int rgb) {
      return (x & 1) == (y & 1) ? rgb : ImageMath.mixColors(0.25F, -6710887, rgb);
   }

   @Override
   public String toString() {
      return "Stylize/Java L&F Stipple";
   }
}

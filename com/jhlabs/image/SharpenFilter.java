package com.jhlabs.image;

public class SharpenFilter extends ConvolveFilter {
   private static float[] sharpenMatrix = new float[]{0.0F, -0.2F, 0.0F, -0.2F, 1.8F, -0.2F, 0.0F, -0.2F, 0.0F};

   public SharpenFilter() {
      super(sharpenMatrix);
   }

   @Override
   public String toString() {
      return "Blur/Sharpen";
   }
}

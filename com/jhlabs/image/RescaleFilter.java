package com.jhlabs.image;

public class RescaleFilter extends TransferFilter {
   private float scale = 1.0F;

   public RescaleFilter() {
   }

   public RescaleFilter(float scale) {
      this.scale = scale;
   }

   @Override
   protected float transferFunction(float v) {
      return v * this.scale;
   }

   public void setScale(float scale) {
      this.scale = scale;
      this.initialized = false;
   }

   public float getScale() {
      return this.scale;
   }

   @Override
   public String toString() {
      return "Colors/Rescale...";
   }
}

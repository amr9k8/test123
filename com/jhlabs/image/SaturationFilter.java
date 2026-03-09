package com.jhlabs.image;

public class SaturationFilter extends PointFilter {
   public float amount = 1.0F;

   public SaturationFilter() {
   }

   public SaturationFilter(float amount) {
      this.amount = amount;
      this.canFilterIndexColorModel = true;
   }

   public void setAmount(float amount) {
      this.amount = amount;
   }

   public float getAmount() {
      return this.amount;
   }

   @Override
   public int filterRGB(int x, int y, int rgb) {
      if (this.amount != 1.0F) {
         int a = rgb & 0xFF000000;
         int r = rgb >> 16 & 0xFF;
         int g = rgb >> 8 & 0xFF;
         int b = rgb & 0xFF;
         int v = (r + g + b) / 3;
         r = PixelUtils.clamp((int)(v + this.amount * (r - v)));
         g = PixelUtils.clamp((int)(v + this.amount * (g - v)));
         b = PixelUtils.clamp((int)(v + this.amount * (b - v)));
         return a | r << 16 | g << 8 | b;
      } else {
         return rgb;
      }
   }

   @Override
   public String toString() {
      return "Colors/Saturation...";
   }
}

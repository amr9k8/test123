package com.jhlabs.image;

public class OpacityFilter extends PointFilter {
   private int opacity;
   private int opacity24;

   public OpacityFilter() {
      this(136);
   }

   public OpacityFilter(int opacity) {
      this.setOpacity(opacity);
   }

   public void setOpacity(int opacity) {
      this.opacity = opacity;
      this.opacity24 = opacity << 24;
   }

   public int getOpacity() {
      return this.opacity;
   }

   @Override
   public int filterRGB(int x, int y, int rgb) {
      return (rgb & 0xFF000000) != 0 ? rgb & 16777215 | this.opacity24 : rgb;
   }

   @Override
   public String toString() {
      return "Colors/Transparency...";
   }
}

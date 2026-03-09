package com.jhlabs.image;

import java.awt.Rectangle;

public class ShapeFilter extends WholeImageFilter {
   public static final int LINEAR = 0;
   public static final int CIRCLE_UP = 1;
   public static final int CIRCLE_DOWN = 2;
   public static final int SMOOTH = 3;
   private float factor = 1.0F;
   protected Colormap colormap;
   private boolean useAlpha = true;
   private boolean invert = false;
   private boolean merge = false;
   private int type;
   private static final int one = 41;
   private static final int sqrt2 = (int)(41.0 * Math.sqrt(2.0));
   private static final int sqrt5 = (int)(41.0 * Math.sqrt(5.0));

   public ShapeFilter() {
      this.colormap = new LinearColormap();
   }

   public void setFactor(float factor) {
      this.factor = factor;
   }

   public float getFactor() {
      return this.factor;
   }

   public void setColormap(Colormap colormap) {
      this.colormap = colormap;
   }

   public Colormap getColormap() {
      return this.colormap;
   }

   public void setUseAlpha(boolean useAlpha) {
      this.useAlpha = useAlpha;
   }

   public boolean getUseAlpha() {
      return this.useAlpha;
   }

   public void setType(int type) {
      this.type = type;
   }

   public int getType() {
      return this.type;
   }

   public void setInvert(boolean invert) {
      this.invert = invert;
   }

   public boolean getInvert() {
      return this.invert;
   }

   public void setMerge(boolean merge) {
      this.merge = merge;
   }

   public boolean getMerge() {
      return this.merge;
   }

   @Override
   protected int[] filterPixels(int width, int height, int[] inPixels, Rectangle transformedSpace) {
      int[] map = new int[width * height];
      this.makeMap(inPixels, map, width, height);
      int max = this.distanceMap(map, width, height);
      this.applyMap(map, inPixels, width, height, max);
      return inPixels;
   }

   public int distanceMap(int[] map, int width, int height) {
      int xmax = width - 3;
      int ymax = height - 3;
      int max = 0;

      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int offset = x + y * width;
            if (map[offset] > 0) {
               int v;
               if (x >= 2 && x <= xmax && y >= 2 && y <= ymax) {
                  v = this.setValue(map, width, offset);
               } else {
                  v = this.setEdgeValue(x, y, map, width, offset, xmax, ymax);
               }

               if (v > max) {
                  max = v;
               }
            }
         }
      }

      for (int y = height - 1; y >= 0; y--) {
         for (int xx = width - 1; xx >= 0; xx--) {
            int offset = xx + y * width;
            if (map[offset] > 0) {
               int vx;
               if (xx >= 2 && xx <= xmax && y >= 2 && y <= ymax) {
                  vx = this.setValue(map, width, offset);
               } else {
                  vx = this.setEdgeValue(xx, y, map, width, offset, xmax, ymax);
               }

               if (vx > max) {
                  max = vx;
               }
            }
         }
      }

      return max;
   }

   private void makeMap(int[] pixels, int[] map, int width, int height) {
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int offset = x + y * width;
            int b = this.useAlpha ? pixels[offset] >> 24 & 0xFF : PixelUtils.brightness(pixels[offset]);
            map[offset] = b * 41 / 10;
         }
      }
   }

   private void applyMap(int[] map, int[] pixels, int width, int height, int max) {
      if (max == 0) {
         max = 1;
      }

      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int offset = x + y * width;
            int m = map[offset];
            float v = 0.0F;
            int sa = 0;
            int sr = 0;
            int sg = 0;
            int sb = 0;
            if (m == 0) {
               sb = 0;
               sg = 0;
               sr = 0;
               int var22 = false;
               sa = pixels[offset] >> 24 & 0xFF;
            } else {
               v = ImageMath.clamp(this.factor * m / max, 0.0F, 1.0F);
               switch (this.type) {
                  case 1:
                     v = ImageMath.circleUp(v);
                     break;
                  case 2:
                     v = ImageMath.circleDown(v);
                     break;
                  case 3:
                     v = ImageMath.smoothStep(0.0F, 1.0F, v);
               }

               if (this.colormap == null) {
                  sr = sg = sb = (int)(v * 255.0F);
               } else {
                  int c = this.colormap.getColor(v);
                  sr = c >> 16 & 0xFF;
                  sg = c >> 8 & 0xFF;
                  sb = c & 0xFF;
               }

               sa = this.useAlpha ? pixels[offset] >> 24 & 0xFF : PixelUtils.brightness(pixels[offset]);
               if (this.invert) {
                  sr = 255 - sr;
                  sg = 255 - sg;
                  sb = 255 - sb;
               }
            }

            if (this.merge) {
               int transp = 255;
               int col = pixels[offset];
               int a = (col & 0xFF000000) >> 24;
               int r = (col & 0xFF0000) >> 16;
               int g = (col & 0xFF00) >> 8;
               int b = col & 0xFF;
               r = sr * r / transp;
               g = sg * g / transp;
               b = sb * b / transp;
               if (r < 0) {
                  r = 0;
               }

               if (r > 255) {
                  r = 255;
               }

               if (g < 0) {
                  g = 0;
               }

               if (g > 255) {
                  g = 255;
               }

               if (b < 0) {
                  b = 0;
               }

               if (b > 255) {
                  b = 255;
               }

               pixels[offset] = a << 24 | r << 16 | g << 8 | b;
            } else {
               pixels[offset] = sa << 24 | sr << 16 | sg << 8 | sb;
            }
         }
      }
   }

   private int setEdgeValue(int x, int y, int[] map, int width, int offset, int xmax, int ymax) {
      int r1 = offset - width - width - 2;
      int r2 = r1 + width;
      int r3 = r2 + width;
      int r4 = r3 + width;
      int r5 = r4 + width;
      if (y != 0 && x != 0 && y != ymax + 2 && x != xmax + 2) {
         int v = map[r2 + 2] + 41;
         int min = v;
         v = map[r3 + 1] + 41;
         if (v < v) {
            min = v;
         }

         v = map[r3 + 3] + 41;
         if (v < min) {
            min = v;
         }

         v = map[r4 + 2] + 41;
         if (v < min) {
            min = v;
         }

         v = map[r2 + 1] + sqrt2;
         if (v < min) {
            min = v;
         }

         v = map[r2 + 3] + sqrt2;
         if (v < min) {
            min = v;
         }

         v = map[r4 + 1] + sqrt2;
         if (v < min) {
            min = v;
         }

         v = map[r4 + 3] + sqrt2;
         if (v < min) {
            min = v;
         }

         if (y != 1 && x != 1 && y != ymax + 1 && x != xmax + 1) {
            v = map[r1 + 1] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r1 + 3] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r2 + 4] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r4 + 4] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r5 + 3] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r5 + 1] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r4] + sqrt5;
            if (v < min) {
               min = v;
            }

            v = map[r2] + sqrt5;
            if (v < min) {
               min = v;
            }

            return map[offset] = min;
         } else {
            return map[offset] = min;
         }
      } else {
         return map[offset] = 41;
      }
   }

   private int setValue(int[] map, int width, int offset) {
      int r1 = offset - width - width - 2;
      int r2 = r1 + width;
      int r3 = r2 + width;
      int r4 = r3 + width;
      int r5 = r4 + width;
      int v = map[r2 + 2] + 41;
      int min = v;
      v = map[r3 + 1] + 41;
      if (v < v) {
         min = v;
      }

      v = map[r3 + 3] + 41;
      if (v < min) {
         min = v;
      }

      v = map[r4 + 2] + 41;
      if (v < min) {
         min = v;
      }

      v = map[r2 + 1] + sqrt2;
      if (v < min) {
         min = v;
      }

      v = map[r2 + 3] + sqrt2;
      if (v < min) {
         min = v;
      }

      v = map[r4 + 1] + sqrt2;
      if (v < min) {
         min = v;
      }

      v = map[r4 + 3] + sqrt2;
      if (v < min) {
         min = v;
      }

      v = map[r1 + 1] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r1 + 3] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r2 + 4] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r4 + 4] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r5 + 3] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r5 + 1] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r4] + sqrt5;
      if (v < min) {
         min = v;
      }

      v = map[r2] + sqrt5;
      if (v < min) {
         min = v;
      }

      return map[offset] = min;
   }

   @Override
   public String toString() {
      return "Stylize/Shapeburst...";
   }
}

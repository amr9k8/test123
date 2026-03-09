package com.jhlabs.composite;

import java.awt.CompositeContext;
import java.awt.RenderingHints;
import java.awt.image.ColorModel;

public final class ScreenComposite extends RGBComposite {
   public ScreenComposite(float alpha) {
      super(alpha);
   }

   @Override
   public CompositeContext createContext(ColorModel srcColorModel, ColorModel dstColorModel, RenderingHints hints) {
      return new ScreenComposite.Context(this.extraAlpha, srcColorModel, dstColorModel);
   }

   static class Context extends RGBComposite.RGBCompositeContext {
      public Context(float alpha, ColorModel srcColorModel, ColorModel dstColorModel) {
         super(alpha, srcColorModel, dstColorModel);
      }

      @Override
      public void composeRGB(int[] src, int[] dst, float alpha) {
         int w = src.length;

         for (int i = 0; i < w; i += 4) {
            int sr = src[i];
            int dir = dst[i];
            int sg = src[i + 1];
            int dig = dst[i + 1];
            int sb = src[i + 2];
            int dib = dst[i + 2];
            int sa = src[i + 3];
            int dia = dst[i + 3];
            int t = (255 - dir) * (255 - sr) + 128;
            int dor = 255 - ((t >> 8) + t >> 8);
            t = (255 - dig) * (255 - sg) + 128;
            int dog = 255 - ((t >> 8) + t >> 8);
            t = (255 - dib) * (255 - sb) + 128;
            int dob = 255 - ((t >> 8) + t >> 8);
            float a = alpha * sa / 255.0F;
            float ac = 1.0F - a;
            dst[i] = (int)(a * dor + ac * dir);
            dst[i + 1] = (int)(a * dog + ac * dig);
            dst[i + 2] = (int)(a * dob + ac * dib);
            dst[i + 3] = (int)(sa * alpha + dia * ac);
         }
      }
   }
}

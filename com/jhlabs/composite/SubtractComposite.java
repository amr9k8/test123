package com.jhlabs.composite;

import java.awt.CompositeContext;
import java.awt.RenderingHints;
import java.awt.image.ColorModel;

public final class SubtractComposite extends RGBComposite {
   public SubtractComposite(float alpha) {
      super(alpha);
   }

   @Override
   public CompositeContext createContext(ColorModel srcColorModel, ColorModel dstColorModel, RenderingHints hints) {
      return new SubtractComposite.Context(this.extraAlpha, srcColorModel, dstColorModel);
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
            int dor = dir - sr;
            if (dor < 0) {
               dor = 0;
            }

            int dog = dig - sg;
            if (dog < 0) {
               dog = 0;
            }

            int dob = dib - sb;
            if (dob < 0) {
               dob = 0;
            }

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

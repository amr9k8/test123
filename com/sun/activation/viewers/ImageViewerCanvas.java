package com.sun.activation.viewers;

import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Image;

public class ImageViewerCanvas extends Canvas {
   private Image canvas_image = null;

   public Dimension getPreferredSize() {
      Dimension var1 = null;
      if (this.canvas_image == null) {
         var1 = new Dimension(200, 200);
      } else {
         var1 = new Dimension(this.canvas_image.getWidth(this), this.canvas_image.getHeight(this));
      }

      return var1;
   }

   public void paint(Graphics var1) {
      if (this.canvas_image != null) {
         var1.drawImage(this.canvas_image, 0, 0, this);
      }
   }

   public void setImage(Image var1) {
      this.canvas_image = var1;
      this.invalidate();
      this.repaint();
   }
}

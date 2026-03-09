package com.sun.activation.viewers;

import java.awt.Dimension;
import java.awt.Image;
import java.awt.MediaTracker;
import java.awt.Panel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.activation.CommandObject;
import javax.activation.DataHandler;

public class ImageViewer extends Panel implements CommandObject {
   private ImageViewerCanvas canvas = null;
   private Image image = null;
   private DataHandler _dh = null;
   private boolean DEBUG = false;

   public ImageViewer() {
      this.canvas = new ImageViewerCanvas();
      this.add(this.canvas);
   }

   public void addNotify() {
      super.addNotify();
      this.invalidate();
      this.validate();
      this.doLayout();
   }

   public Dimension getPreferredSize() {
      return this.canvas.getPreferredSize();
   }

   public void setCommandContext(String var1, DataHandler var2) throws IOException {
      this._dh = var2;
      this.setInputStream(this._dh.getInputStream());
   }

   private void setInputStream(InputStream var1) throws IOException {
      MediaTracker var2 = new MediaTracker(this);
      int var3 = 0;
      byte[] var4 = new byte[1024];
      ByteArrayOutputStream var5 = new ByteArrayOutputStream();

      while ((var3 = var1.read(var4)) > 0) {
         var5.write(var4, 0, var3);
      }

      var1.close();
      this.image = this.getToolkit().createImage(var5.toByteArray());
      var2.addImage(this.image, 0);

      try {
         var2.waitForID(0);
         var2.waitForAll();
         if (var2.statusID(0, true) != 8) {
            System.out.println("Error occured in image loading = " + var2.getErrorsID(0));
         }
      } catch (InterruptedException var6) {
         throw new IOException("Error reading image data");
      }

      this.canvas.setImage(this.image);
      if (this.DEBUG) {
         System.out.println("calling invalidate");
      }
   }
}

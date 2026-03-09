package com.sun.activation.viewers;

import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Panel;
import java.awt.TextArea;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import javax.activation.CommandObject;
import javax.activation.DataHandler;

public class TextViewer extends Panel implements CommandObject {
   private TextArea text_area = null;
   private File text_file = null;
   private String text_buffer = null;
   private DataHandler _dh = null;
   private boolean DEBUG = false;

   public TextViewer() {
      this.setLayout(new GridLayout(1, 1));
      this.text_area = new TextArea("", 24, 80, 1);
      this.text_area.setEditable(false);
      this.add(this.text_area);
   }

   public void addNotify() {
      super.addNotify();
      this.invalidate();
   }

   public Dimension getPreferredSize() {
      return this.text_area.getMinimumSize(24, 80);
   }

   public void setCommandContext(String var1, DataHandler var2) throws IOException {
      this._dh = var2;
      this.setInputStream(this._dh.getInputStream());
   }

   public void setInputStream(InputStream var1) throws IOException {
      int var2 = 0;
      ByteArrayOutputStream var3 = new ByteArrayOutputStream();
      byte[] var4 = new byte[1024];

      while ((var2 = var1.read(var4)) > 0) {
         var3.write(var4, 0, var2);
      }

      var1.close();
      this.text_buffer = var3.toString();
      this.text_area.setText(this.text_buffer);
   }
}

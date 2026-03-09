package com.sun.activation.viewers;

import java.awt.Button;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Panel;
import java.awt.TextArea;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import javax.activation.CommandObject;
import javax.activation.DataHandler;

public class TextEditor extends Panel implements CommandObject, ActionListener {
   private TextArea text_area = null;
   private GridBagLayout panel_gb = null;
   private Panel button_panel = null;
   private Button save_button = null;
   private File text_file = null;
   private String text_buffer = null;
   private InputStream data_ins = null;
   private FileInputStream fis = null;
   private DataHandler _dh = null;
   private boolean DEBUG = false;

   public TextEditor() {
      this.panel_gb = new GridBagLayout();
      this.setLayout(this.panel_gb);
      this.button_panel = new Panel();
      this.button_panel.setLayout(new FlowLayout());
      this.save_button = new Button("SAVE");
      this.button_panel.add(this.save_button);
      this.addGridComponent(this, this.button_panel, this.panel_gb, 0, 0, 1, 1, 1, 0);
      this.text_area = new TextArea("This is text", 24, 80, 1);
      this.text_area.setEditable(true);
      this.addGridComponent(this, this.text_area, this.panel_gb, 0, 1, 1, 2, 1, 1);
      this.save_button.addActionListener(this);
   }

   public void actionPerformed(ActionEvent var1) {
      if (var1.getSource() == this.save_button) {
         this.performSaveOperation();
      }
   }

   private void addGridComponent(Container var1, Component var2, GridBagLayout var3, int var4, int var5, int var6, int var7, int var8, int var9) {
      GridBagConstraints var10 = new GridBagConstraints();
      var10.gridx = var4;
      var10.gridy = var5;
      var10.gridwidth = var6;
      var10.gridheight = var7;
      var10.fill = 1;
      var10.weighty = var9;
      var10.weightx = var8;
      var10.anchor = 10;
      var3.setConstraints(var2, var10);
      var1.add(var2);
   }

   public void addNotify() {
      super.addNotify();
      this.invalidate();
   }

   public Dimension getPreferredSize() {
      return this.text_area.getMinimumSize(24, 80);
   }

   private void performSaveOperation() {
      OutputStream var1 = null;

      try {
         var1 = this._dh.getOutputStream();
      } catch (Exception var5) {
      }

      String var2 = this.text_area.getText();
      if (var1 == null) {
         System.out.println("Invalid outputstream in TextEditor!");
         System.out.println("not saving!");
      }

      try {
         var1.write(var2.getBytes());
         var1.flush();
         var1.close();
      } catch (IOException var4) {
         System.out.println("TextEditor Save Operation failed with: " + var4);
      }
   }

   public void setCommandContext(String var1, DataHandler var2) throws IOException {
      this._dh = var2;
      this.setInputStream(this._dh.getInputStream());
   }

   public void setInputStream(InputStream var1) throws IOException {
      byte[] var2 = new byte[1024];
      ByteArrayOutputStream var3 = new ByteArrayOutputStream();
      int var4 = 0;

      while ((var4 = var1.read(var2)) > 0) {
         var3.write(var2, 0, var4);
      }

      var1.close();
      this.text_buffer = var3.toString();
      this.text_area.setText(this.text_buffer);
   }
}

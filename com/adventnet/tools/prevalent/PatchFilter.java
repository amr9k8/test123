package com.adventnet.tools.prevalent;

import java.io.File;
import javax.swing.filechooser.FileFilter;

public class PatchFilter extends FileFilter {
   private String exten;

   public PatchFilter(String text) {
      this.exten = text;
   }

   @Override
   public boolean accept(File f) {
      return f.isDirectory() ? true : this.isExtensionPatch(f);
   }

   @Override
   public String getDescription() {
      return "License Files(*.xml)";
   }

   private boolean isExtensionPatch(File file) {
      String fileName = file.getName();
      int index = fileName.lastIndexOf(".xml");
      String extension = fileName.substring(index + 1, fileName.length());
      return extension.equals(this.exten);
   }
}

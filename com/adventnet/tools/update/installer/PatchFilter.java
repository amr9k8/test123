package com.adventnet.tools.update.installer;

import java.applet.Applet;
import java.io.File;
import javax.swing.filechooser.FileFilter;

public class PatchFilter extends FileFilter {
   private String exten;
   static BuilderResourceBundle resourceBundle = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   private ParameterObject po = null;
   private Applet applet = null;

   public PatchFilter(String text) {
      this.exten = text;
   }

   @Override
   public boolean accept(File f) {
      return f.isDirectory() ? true : this.isExtensionPatch(f);
   }

   @Override
   public String getDescription() {
      if (this.getParameter("RESOURCE_PROPERTIES") != null) {
         this.localePropertiesFileName = this.getParameter("RESOURCE_PROPERTIES");
      }

      resourceBundle = Utility.getBundle(this.localePropertiesFileName, this.getParameter("RESOURCE_LOCALE"), this.applet);
      return resourceBundle.getString("Patch Files(*.ppm)");
   }

   private boolean isExtensionPatch(File file) {
      String fileName = file.getName();
      int index = fileName.lastIndexOf(".ppm");
      String extension = fileName.substring(index + 1, fileName.length());
      return extension.equals(this.exten);
   }

   public String getParameter(String input) {
      if (this.po != null && this.po.getParameter(input) != null) {
         return (String)this.po.getParameter(input);
      } else {
         String value = null;
         if (this.applet != null) {
            value = this.applet.getParameter(input);
         } else {
            value = (String)Utility.getParameter(input);
         }

         if (value == null) {
            if (input.equals("RESOURCE_LOCALE")) {
               value = "en_US";
            }

            if (input.equals("RESOURCE_PROPERTIES")) {
               value = "UpdateManagerResources";
            }
         }

         return value;
      }
   }
}

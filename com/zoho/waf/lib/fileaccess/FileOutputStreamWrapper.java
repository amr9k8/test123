package com.zoho.waf.lib.fileaccess;

import java.io.FileNotFoundException;
import java.io.FileOutputStream;

public class FileOutputStreamWrapper extends FileOutputStream {
   FileOutputStreamWrapper(FileAccessWrapper fileAccessWrapper, boolean append) throws FileNotFoundException {
      super(fileAccessWrapper.getValidatedFile(), append);
   }
}

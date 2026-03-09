package com.zoho.waf.lib.fileaccess;

import java.io.FileInputStream;
import java.io.FileNotFoundException;

public class FileInputStreamWrapper extends FileInputStream {
   FileInputStreamWrapper(FileAccessWrapper fileAccessWrapper) throws FileNotFoundException {
      super(fileAccessWrapper.getValidatedFile());
   }
}

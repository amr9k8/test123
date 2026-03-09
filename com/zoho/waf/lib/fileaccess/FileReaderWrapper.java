package com.zoho.waf.lib.fileaccess;

import java.io.FileNotFoundException;
import java.io.FileReader;

public class FileReaderWrapper extends FileReader {
   FileReaderWrapper(FileAccessWrapper fileAccessWrapper) throws FileNotFoundException {
      super(fileAccessWrapper.getValidatedFile());
   }
}

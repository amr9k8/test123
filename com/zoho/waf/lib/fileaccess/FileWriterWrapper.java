package com.zoho.waf.lib.fileaccess;

import java.io.FileWriter;
import java.io.IOException;

public class FileWriterWrapper extends FileWriter {
   FileWriterWrapper(FileAccessWrapper fileAccessWrapper, boolean append) throws IOException {
      super(fileAccessWrapper.getValidatedFile(), append);
   }
}

package com.manageengine.ads.fw.common.file;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

public interface FileAdapter {
   OutputStream writeUserFile(String var1) throws Exception;

   OutputStream writeCommonFile(String var1) throws Exception;

   OutputStream writeFile(Long var1, String var2) throws Exception;

   OutputStream overWriteUserFile(String var1) throws Exception;

   OutputStream overWriteFile(Long var1, String var2) throws Exception;

   OutputStream overWriteFile(Long var1, String var2, String var3) throws Exception;

   OutputStream overWriteFile(Long var1, String var2, String var3, String var4) throws Exception;

   InputStream readUserFile(String var1) throws Exception;

   InputStream readCommonFile(String var1) throws Exception;

   InputStream readFile(Long var1, String var2) throws Exception;

   boolean deleteUserFile(String var1) throws Exception;

   boolean deleteCommonFile(String var1) throws Exception;

   boolean deleteFile(Long var1, String var2) throws Exception;

   Boolean isCommonFileExists(String var1) throws Exception;

   List<String> getCommonFileNames(String var1, String var2) throws Exception;

   InputStream readUserFile(Long var1, String var2) throws Exception;

   OutputStream encryptFile(String var1, OutputStream var2, boolean var3, String var4) throws Exception;

   InputStream decryptFile(String var1, InputStream var2, boolean var3, String var4) throws Exception;
}

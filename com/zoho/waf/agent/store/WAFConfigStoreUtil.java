package com.zoho.waf.agent.store;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.util.FileUtil;
import com.zoho.waf.util.JSONUtil;
import com.zoho.waf.util.XMLUtil;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import com.zoho.waf.util.format.JSONDataFormat;
import com.zoho.waf.util.format.JSONDataFormatIterator;
import com.zoho.waf.util.format.XMLDataFormat;
import com.zoho.waf.util.format.XMLDataFormatIterator;
import com.zoho.waf.util.json.JSONFactory;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

public final class WAFConfigStoreUtil {
   private static final Logger LOGGER = Logger.getLogger(WAFConfigStoreUtil.class.getName());

   static DataFormat getDataFromXMLFile(File file) throws GeneralException {
      String data = getDataAsStringFromFile(file);
      if (data == null) {
         return null;
      } else {
         try {
            Document object = XMLUtil.parse(data);
            return new XMLDataFormat(object.getDocumentElement());
         } catch (IOException | SAXException var4) {
            LOGGER.log(Level.SEVERE, "Parsing xml document from the file {0} fails with exception : {1}", new Object[]{file.getName(), var4.getMessage()});
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var4);
         }
      }
   }

   private static Element getXMLDocumentElementFromResource(String resourceName) throws GeneralException {
      InputStream inputStream = WAFConfigStoreUtil.class.getResourceAsStream(resourceName);
      if (inputStream != null) {
         try {
            Document object = XMLUtil.parse(inputStream);
            return object.getDocumentElement();
         } catch (IOException | SAXException var4) {
            LOGGER.log(
               Level.SEVERE, "Parsing xml document from the resource name {0} fails with exception : {1}", new Object[]{resourceName, var4.getMessage()}
            );
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var4);
         }
      } else {
         return null;
      }
   }

   static DataFormat getDataFromResource(String resourceName) throws GeneralException {
      Element element = getXMLDocumentElementFromResource(resourceName);
      return element != null ? new XMLDataFormat(element) : null;
   }

   static DataFormatIterator getDataIteratorFromResource(String resourceName) throws GeneralException {
      Element element = getXMLDocumentElementFromResource(resourceName);
      if (element != null) {
         Collection childElements = XMLUtil.getChildElements(element);
         return new XMLDataFormatIterator(childElements.iterator());
      } else {
         return null;
      }
   }

   static Collection<DataFormat> getDataAsCollectionFromXMLFile(File file, String dataName) throws GeneralException {
      DataFormat data = getDataFromXMLFile(file);
      return data != null ? data.getAllChildAsFormat(dataName) : null;
   }

   static DataFormatIterator getDataAsIteratorFromXMLFile(File file, String dataName) throws GeneralException {
      DataFormat data = getDataFromXMLFile(file);
      return data != null ? data.getAllChildFormatIterator(dataName) : null;
   }

   static String getDataAsStringFromFile(File file) throws GeneralException {
      if (file.exists()) {
         try {
            String fileContentAsString = new String(FileUtil.readFile(file, 104857600));
            if (fileContentAsString.isEmpty()) {
               LOGGER.log(Level.WARNING, "Emtpy file content found for file: {0}", file);
               return null;
            } else {
               return fileContentAsString;
            }
         } catch (IllegalStateException | IOException var2) {
            LOGGER.log(Level.SEVERE, "Exception while reading local file: {0}. Exception: {1}", new Object[]{file, var2.getMessage()});
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var2);
         }
      } else {
         return null;
      }
   }

   private static String getDataAsStringFromResource(String resourceName) {
      InputStream inputStream = WAFConfigStoreUtil.class.getResourceAsStream(resourceName);
      return inputStream != null ? StreamUtil.convertInputStreamAsStringWithTrim(inputStream) : null;
   }

   static DataFormat getDataFromJSONFile(File file) throws GeneralException {
      String data = getDataAsStringFromFile(file);
      if (data == null) {
         return null;
      } else {
         try {
            JSONObject object = JSONFactory.library().desJSONObject(data);
            return new JSONDataFormat(object);
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "Exception : {0} while reading local file: {1}", new Object[]{var3.getMessage(), file});
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var3);
         }
      }
   }

   static DataFormatIterator getDataAsIteratorFromJSONFile(File file) throws GeneralException {
      String data = getDataAsStringFromFile(file);
      if (data == null) {
         return null;
      } else {
         try {
            return new JSONDataFormatIterator(JSONFactory.library().desJSONArray(data).iterator());
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "Exception : {0} while reading local file: {1}", new Object[]{var3.getMessage(), file});
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var3);
         }
      }
   }

   static Collection<DataFormat> getDataAsCollectionFromJSONFile(File file) throws GeneralException {
      String data = getDataAsStringFromFile(file);
      if (data == null) {
         return null;
      } else {
         try {
            return JSONUtil.toDataFormat(JSONFactory.library().desJSONArray(data));
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "Exception : {0} while reading local file: {1}", new Object[]{var3.getMessage(), file});
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var3);
         }
      }
   }

   static void createDirectories(File directory) throws WAFAgentException {
      try {
         Files.createDirectories(directory.toPath());
      } catch (IOException var2) {
         LOGGER.log(Level.SEVERE, "Local store directory {0} creation failed. Exception {0}", new Object[]{directory, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED, var2);
      }
   }

   static void storeJSONToLocal(DataFormatIterator dataIterator, File file) throws GeneralException {
      JSONArray array = new JSONArray();

      while (dataIterator.hasNext()) {
         array.put(dataIterator.next().getOriginal());
      }

      storeToLocal(array.toString(), file);
   }

   static void storeToLocal(DataFormat data, File file) throws GeneralException {
      storeToLocal(data.getOriginal().toString(), file);
   }

   static void storeToLocal(String data, File file) throws GeneralException {
      if (!file.getParentFile().exists()) {
         LOGGER.log(Level.INFO, "Local cache directory created successfully. File: {0}", file);
         createDirectories(file.getParentFile());
      }

      File tmpFile = getTempFile(file);

      try {
         FileUtil.writeFile(tmpFile, data);
         saveTmpToPersistantFile(tmpFile, file);
         LOGGER.log(Level.INFO, "File has been cached locally successfully. File: {0}", file);
      } catch (IOException var4) {
         LOGGER.log(Level.SEVERE, "Failed to store into the local file  {0}", file);
         throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var4);
      }
   }

   static File getTempFile(File file) {
      return new File(file + ".tmp");
   }

   static void saveTmpToPersistantFile(File tmpFile, File origFile) throws IOException {
      Path sourcePath = tmpFile.toPath();
      Path destinationPath = origFile.toPath();
      Files.move(sourcePath, destinationPath, StandardCopyOption.REPLACE_EXISTING);
   }
}

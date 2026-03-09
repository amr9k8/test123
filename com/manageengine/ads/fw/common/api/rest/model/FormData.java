package com.manageengine.ads.fw.common.api.rest.model;

import com.adventnet.iam.security.UploadedFileItem;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class FormData {
   private final Map<String, List<UploadedFileItem>> formFileData = new HashMap<>();
   private final Map<String, String[]> formTextData;

   public FormData(List<UploadedFileItem> uploadedFileItemsList, Map<String, String[]> parameterMap) {
      uploadedFileItemsList.forEach(item -> {
         String key = item.getFieldName();
         this.addFormFileData(key, item);
      });
      this.formTextData = parameterMap;
   }

   private void addFormFileData(String key, UploadedFileItem value) {
      if (this.formFileData.containsKey(key)) {
         this.formFileData.get(key).add(value);
      } else {
         List<UploadedFileItem> formFileDataEntries = new ArrayList<>();
         formFileDataEntries.add(value);
         this.addFormFileData(key, formFileDataEntries);
      }
   }

   private void addFormFileData(String key, List<UploadedFileItem> value) {
      if (this.formFileData.containsKey(key)) {
         this.formFileData.get(key).addAll(value);
      } else {
         this.formFileData.put(key, value);
      }
   }

   public File getFile(String key) {
      return this.formFileData.containsKey(key) ? this.formFileData.get(key).get(0).getUploadedFile() : null;
   }

   public String getFileName(String key) {
      return this.formFileData.containsKey(key) ? this.formFileData.get(key).get(0).getFileName() : null;
   }

   public Long getFileSize(String key) {
      return this.formFileData.containsKey(key) ? this.formFileData.get(key).get(0).getFileSize() : null;
   }

   public List<File> getFileList(String key) {
      return this.formFileData.containsKey(key)
         ? this.formFileData.get(key).stream().<File>map(UploadedFileItem::getUploadedFile).collect(Collectors.toList())
         : null;
   }

   public List<UploadedFileItem> getUploadedFileItemList(String key) {
      return this.formFileData.containsKey(key) ? this.formFileData.get(key) : null;
   }

   public String getText(String key) {
      return this.formTextData.containsKey(key) ? this.formTextData.get(key)[0] : null;
   }
}

package com.manageengine.ads.fw.logparser.parser.extractors;

import java.util.HashMap;

public abstract class BaseFieldExtractor {
   protected final Long formatId;

   public BaseFieldExtractor(Long formatId) {
      this.formatId = formatId;
   }

   public abstract HashMap<String, Object> getFieldsAsMap(String var1) throws Exception;
}

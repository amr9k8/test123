package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.def.BlobDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class BlobRule extends Rule {
   private long maxSize;
   private Rule mimeTypeRule;
   private TypeDefinition.TYPE type;

   public BlobRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   @Override
   protected void initialize(DataFormat data) throws RuleException {
      super.initialize(data);
      this.maxSize = WAFCommonUtil.toLong(data.get(BlobDefinition.BLOB_PROPERTY.MAX_SIZE.getName()));
      DataFormat mimeTypeData = data.getFirstChildAsFormat(BlobDefinition.BLOB_PROPERTY.MIME_TYPE.getName());
      if (mimeTypeData != null) {
         this.mimeTypeRule = this.getRuleEngineManager().getRuleInstance(this, mimeTypeData);
      }

      String typeStr = data.getString("TYPE");
      if (typeStr != null) {
         this.type = TypeDefinition.TYPE.valueOf(StringUtil.toUpperCase(typeStr));
      }
   }

   public long getMaxSize() {
      return this.maxSize;
   }

   public Rule getMimeTypeRule() {
      return this.mimeTypeRule;
   }

   @Override
   public boolean isEmptyRule() {
      return this.getMaxSize() == -1L && (this.getMimeTypeRule() == null || this.getMimeTypeRule().isEmptyRule());
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getMaxSize() != -1L) {
         data.put(BlobDefinition.BLOB_PROPERTY.MAX_SIZE.getName(), this.getMaxSize());
      }

      if (this.getMimeTypeRule() != null) {
         data.putChildViaFormat(BlobDefinition.BLOB_PROPERTY.MIME_TYPE.getName(), this.getMimeTypeRule().getData(formatter));
      }

      if (this.type != null) {
         data.put("TYPE", this.type.getName());
      }

      return data;
   }
}

package com.adventnet.db.persistence.metadata;

import java.io.Serializable;
import org.json.JSONException;
import org.json.JSONObject;

public class UniqueValueGeneration implements Serializable {
   private static final long serialVersionUID = 974417217341705752L;
   private String generatorName;
   private String nameColumn;
   private boolean isInstanceSpecificSeqGenEnabled = false;
   private int generatorType = 1;
   private String generatorClass;
   public static final int TABLE_SEQGEN = 1;
   public static final int TEMPLATE_SEQGEN = 2;

   public String getGeneratorName() {
      return this.generatorName;
   }

   public void setGeneratorName(String v) {
      this.generatorName = v;
   }

   public void setGeneratorType(int type) {
      this.generatorType = type;
   }

   public int getGeneratorType() {
      return this.generatorType;
   }

   public String getGeneratorNameForTemplateInstance(String templateInstanceName, String colName) {
      return templateInstanceName + "." + colName;
   }

   @Override
   public int hashCode() {
      return this.generatorName.hashCode() + (this.nameColumn != null ? 2 * this.nameColumn.hashCode() : 0);
   }

   @Override
   public boolean equals(Object uvg) {
      if (uvg instanceof UniqueValueGeneration) {
         UniqueValueGeneration u = (UniqueValueGeneration)uvg;
         return u.hashCode() == this.hashCode();
      } else {
         return false;
      }
   }

   public void setNameColumn(String nameCol) {
      this.nameColumn = nameCol;
   }

   public String getNameColumn() {
      return this.nameColumn;
   }

   public void setGeneratorClass(String generatorClass) {
      this.generatorClass = generatorClass;
   }

   public String getGeneratorClass() {
      return this.generatorClass;
   }

   public void setInstanceSpecificSequenceGenerator(boolean isEnabled) {
      this.isInstanceSpecificSeqGenEnabled = isEnabled;
   }

   public boolean isInstanceSpecificSequenceGeneratorEnabled() {
      return this.isInstanceSpecificSeqGenEnabled;
   }

   public void validate() {
      if (this.generatorType == 1 && this.isInstanceSpecificSeqGenEnabled) {
         throw new IllegalArgumentException(
            "Instance-specific sequence-generator cannot be enabled for Non-template table. Generator Name: " + this.generatorName
         );
      }
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("generatorname", this.generatorName);
      jsonObject.put("generatorclass", this.generatorClass);
      return jsonObject;
   }
}

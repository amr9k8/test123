package com.adventnet.persistence;

import org.json.JSONException;
import org.json.JSONObject;

public class JsonStringDataTypeValidator implements DataTypeValidator {
   @Override
   public void validate(Object value) {
      try {
         if (value != null) {
            new JSONObject(value.toString());
         }
      } catch (JSONException var3) {
         throw new IllegalArgumentException(var3.getMessage(), var3);
      }
   }
}

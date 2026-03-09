package com.manageengine.ads.fw.common.table.converter;

import java.util.Map;

public interface DataConverter<E, T> {
   T transform(T var1, Map<E, T> var2, Map<Object, Object> var3);

   Object[] getArguments();
}

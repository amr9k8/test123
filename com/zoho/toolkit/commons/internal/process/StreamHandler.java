package com.zoho.toolkit.commons.internal.process;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.function.Supplier;

public interface StreamHandler<R> {
   void onOutputStream(Supplier<OutputStream> var1);

   void onInputStream(Supplier<InputStream> var1);

   void onErrorStream(Supplier<InputStream> var1);

   ErrorState errorState();

   R result();

   void cleanup();
}

package com.manageengine.ads.fw.onpremise.datasource;

public interface QueryDataHandler<T, U> {
   T getData(U var1) throws Exception;
}

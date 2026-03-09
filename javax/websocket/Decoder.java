package javax.websocket;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.ByteBuffer;

public interface Decoder {
   void init(EndpointConfig var1);

   void destroy();

   public interface Binary<T> extends Decoder {
      T decode(ByteBuffer var1) throws DecodeException;

      boolean willDecode(ByteBuffer var1);
   }

   public interface BinaryStream<T> extends Decoder {
      T decode(InputStream var1) throws DecodeException, IOException;
   }

   public interface Text<T> extends Decoder {
      T decode(String var1) throws DecodeException;

      boolean willDecode(String var1);
   }

   public interface TextStream<T> extends Decoder {
      T decode(Reader var1) throws DecodeException, IOException;
   }
}

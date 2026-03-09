package com.zoho.authentication.apache.httpclient;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

public final class ByteArrayBuilder {
   private CharsetEncoder charsetEncoder;
   private ByteBuffer buffer;

   public ByteArrayBuilder() {
   }

   public ByteArrayBuilder(int initialCapacity) {
      this.buffer = ByteBuffer.allocate(initialCapacity);
   }

   public int capacity() {
      return this.buffer != null ? this.buffer.capacity() : 0;
   }

   static ByteBuffer ensureFreeCapacity(ByteBuffer buffer, int capacity) {
      if (buffer == null) {
         return ByteBuffer.allocate(capacity);
      } else if (buffer.remaining() < capacity) {
         ByteBuffer newBuffer = ByteBuffer.allocate(buffer.position() + capacity);
         ((Buffer)buffer).flip();
         newBuffer.put(buffer);
         return newBuffer;
      } else {
         return buffer;
      }
   }

   static ByteBuffer encode(ByteBuffer buffer, CharBuffer in, CharsetEncoder encoder) throws CharacterCodingException {
      int capacity = (int)(in.remaining() * encoder.averageBytesPerChar());
      ByteBuffer out = ensureFreeCapacity(buffer, capacity);

      while (true) {
         CoderResult result = in.hasRemaining() ? encoder.encode(in, out, true) : CoderResult.UNDERFLOW;
         if (result.isError()) {
            result.throwException();
         }

         if (result.isUnderflow()) {
            result = encoder.flush(out);
         }

         if (result.isUnderflow()) {
            return out;
         }

         if (result.isOverflow()) {
            out = ensureFreeCapacity(out, capacity);
         }
      }
   }

   public void ensureFreeCapacity(int freeCapacity) {
      this.buffer = ensureFreeCapacity(this.buffer, freeCapacity);
   }

   private void doAppend(CharBuffer charBuffer) {
      if (this.charsetEncoder == null) {
         this.charsetEncoder = StandardCharsets.US_ASCII
            .newEncoder()
            .onMalformedInput(CodingErrorAction.IGNORE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE);
      }

      this.charsetEncoder.reset();

      try {
         this.buffer = encode(this.buffer, charBuffer, this.charsetEncoder);
      } catch (CharacterCodingException var3) {
         throw new IllegalStateException("Unexpected character coding error", var3);
      }
   }

   public ByteArrayBuilder charset(Charset charset) {
      if (charset == null) {
         this.charsetEncoder = null;
      } else {
         this.charsetEncoder = charset.newEncoder().onMalformedInput(CodingErrorAction.IGNORE).onUnmappableCharacter(CodingErrorAction.REPLACE);
      }

      return this;
   }

   public ByteArrayBuilder append(byte[] b, int off, int len) {
      if (b == null) {
         return this;
      } else if (off >= 0 && off <= b.length && len >= 0 && off + len >= 0 && off + len <= b.length) {
         this.ensureFreeCapacity(len);
         this.buffer.put(b, off, len);
         return this;
      } else {
         throw new IndexOutOfBoundsException("off: " + off + " len: " + len + " b.length: " + b.length);
      }
   }

   public ByteArrayBuilder append(byte[] b) {
      return b == null ? this : this.append(b, 0, b.length);
   }

   public ByteArrayBuilder append(CharBuffer charBuffer) {
      if (charBuffer == null) {
         return this;
      } else {
         this.doAppend(charBuffer);
         return this;
      }
   }

   public ByteArrayBuilder append(char[] b, int off, int len) {
      if (b == null) {
         return this;
      } else if (off >= 0 && off <= b.length && len >= 0 && off + len >= 0 && off + len <= b.length) {
         return this.append(CharBuffer.wrap(b, off, len));
      } else {
         throw new IndexOutOfBoundsException("off: " + off + " len: " + len + " b.length: " + b.length);
      }
   }

   public ByteArrayBuilder append(char[] b) {
      return b == null ? this : this.append(b, 0, b.length);
   }

   public ByteArrayBuilder append(String s) {
      return s == null ? this : this.append(CharBuffer.wrap(s));
   }

   public ByteBuffer toByteBuffer() {
      return this.buffer != null ? this.buffer.duplicate() : ByteBuffer.allocate(0);
   }

   public byte[] toByteArray() {
      if (this.buffer == null) {
         return new byte[0];
      } else {
         ((Buffer)this.buffer).flip();
         byte[] b = new byte[this.buffer.remaining()];
         this.buffer.get(b);
         ((Buffer)this.buffer).clear();
         return b;
      }
   }

   public void reset() {
      if (this.charsetEncoder != null) {
         this.charsetEncoder.reset();
      }

      if (this.buffer != null) {
         ((Buffer)this.buffer).clear();
      }
   }

   @Override
   public String toString() {
      return this.buffer != null ? this.buffer.toString() : "null";
   }
}

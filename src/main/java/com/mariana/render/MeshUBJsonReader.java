package com.mariana.render;

import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.UBJsonReader;
import java.io.DataInputStream;
import java.io.IOException;

/** G3d loader reader: mesh buffers need primitive arrays, not a JsonValue per number.
 * Only vertices/indices use packed values; G3dModelLoader consumes those through asFloatArray/asShortArray.
 * Other arrays retain children for transforms, colors and animation parsing.
 */
final class MeshUBJsonReader extends UBJsonReader {
    private String member;

    @Override protected String parseString(DataInputStream input, boolean optional, byte type) throws IOException {
        String value=super.parseString(input, optional, type);
        if(optional)member=value;
        return value;
    }

    @Override protected JsonValue parse(DataInputStream input, byte type) throws IOException {
        String key=member;
        member=null;
        if(type=='[' && input.markSupported()
            && ("vertices".equals(key) || (oldFormat && "indices".equals(key)))) {
            input.mark(12);
            int marker=input.readUnsignedByte();
            if(marker=='$') {
                int element=input.readUnsignedByte();
                int countMarker=input.readUnsignedByte();
                if(countMarker=='#' && (("vertices".equals(key) && element=='d')
                    || ("indices".equals(key) && element=='i'))) {
                    long count=parseSize(input, false, -1);
                    if(count<0 || count>Integer.MAX_VALUE)throw new IOException("Invalid mesh array count: "+count);
                    if(element=='d') {
                        float[] values=new float[(int)count];
                        for(int i=0;i<values.length;i++)values[i]=input.readFloat();
                        return new JsonValue(JsonValue.ValueType.array) {
                            { size=values.length; }
                            @Override public float[] asFloatArray() { return values; }
                        };
                    }
                    short[] values=new short[(int)count];
                    for(int i=0;i<values.length;i++)values[i]=input.readShort();
                    return new JsonValue(JsonValue.ValueType.array) {
                        { size=values.length; }
                        @Override public short[] asShortArray() { return values; }
                    };
                }
            }
            input.reset();
        }
        return super.parse(input, type);
    }
}

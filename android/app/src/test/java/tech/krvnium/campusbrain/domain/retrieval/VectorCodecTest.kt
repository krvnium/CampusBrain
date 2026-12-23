package tech.krvnium.campusbrain.domain.retrieval

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VectorCodecTest {
    @Test
    fun encodeDecodeRoundTripsLittleEndianFloatValues() {
        val input = floatArrayOf(1.25f, -2.5f, 0f, 3.1415927f)

        val encoded = VectorCodec.encode(input)
        val decoded = VectorCodec.decode(encoded)

        assertArrayEquals(input, decoded, 0f)
        assertArrayEquals(byteArrayOf(0x00, 0x00, 0xA0.toByte(), 0x3F), encoded.copyOfRange(0, 4))
    }

    @Test
    fun decodeRejectsByteArraysWithoutWholeFloats() {
        assertThrows(IllegalArgumentException::class.java) {
            VectorCodec.decode(byteArrayOf(1, 2, 3))
        }
    }
}

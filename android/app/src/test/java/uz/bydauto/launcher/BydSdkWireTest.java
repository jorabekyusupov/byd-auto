package uz.bydauto.launcher;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONException;
import org.junit.Test;

public class BydSdkWireTest {
    @Test
    public void proofDependsOnTokenLabelAndOrder() {
        String proof = BydSdkWire.proof("token", "srv", "a", "b");
        assertEquals(proof, BydSdkWire.proof("token", "srv", "a", "b"));
        assertNotEquals(proof, BydSdkWire.proof("other", "srv", "a", "b"));
        assertNotEquals(proof, BydSdkWire.proof("token", "cli", "a", "b"));
        assertNotEquals(proof, BydSdkWire.proof("token", "srv", "b", "a"));
        assertTrue(BydSdkWire.proofMatches(proof, proof));
        assertFalse(BydSdkWire.proofMatches("", proof));
        assertFalse(BydSdkWire.proofMatches(null, proof));
    }

    @Test
    public void noncesAreFresh() {
        assertNotEquals(BydSdkWire.newNonce(), BydSdkWire.newNonce());
    }

    @Test
    public void primitiveTypesRoundTrip() throws JSONException {
        Class<?>[] types = {int.class, double.class, String.class, int[].class};
        JSONArray encoded = BydSdkWire.encodeTypes(types);
        assertArrayEquals(types, BydSdkWire.decodeTypes(encoded));
        Object[] args = BydSdkWire.decodeArguments(
                BydSdkWire.encodeArguments(new Object[]{3, 2.5, "x", new int[]{1, 2}}), types);
        assertEquals(3, args[0]);
        assertEquals(2.5, args[1]);
        assertEquals("x", args[2]);
        assertArrayEquals(new int[]{1, 2}, (int[]) args[3]);
    }

    @Test
    public void numberTypeArgumentOfAFeatureReadRoundTrips() throws JSONException {
        Class<?>[] types = {int[].class, Class.class};
        Class<?>[] decodedTypes = BydSdkWire.decodeTypes(BydSdkWire.encodeTypes(types));
        assertArrayEquals(types, decodedTypes);
        Object[] decoded = BydSdkWire.decodeArguments(
                BydSdkWire.encodeArguments(new Object[]{new int[]{7}, double.class}), decodedTypes);
        assertArrayEquals(new int[]{7}, (int[]) decoded[0]);
        assertEquals(double.class, decoded[1]);
    }

    @Test(expected = JSONException.class)
    public void aClassArgumentThatIsNotANumberTypeIsRejected() throws JSONException {
        BydSdkWire.decodeArguments(BydSdkWire.encodeArguments(new Object[]{String.class}),
                new Class<?>[]{Class.class});
    }

    @Test(expected = JSONException.class)
    public void arbitraryClassTypesAreRejected() throws JSONException {
        BydSdkWire.decodeTypes(new JSONArray().put("java.lang.Runtime"));
    }

    @Test
    public void unknownStateDecodesAsError() throws JSONException {
        BydSdk.Reply reply = BydSdkWire.decodeReply(new org.json.JSONObject().put("state", "NOPE"));
        assertEquals(BydSdk.State.ERROR, reply.state());
        reply = BydSdkWire.decodeReply(new org.json.JSONObject().put("state", "NOT_SENT"));
        assertEquals(BydSdk.State.NOT_SENT, reply.state());
    }
}

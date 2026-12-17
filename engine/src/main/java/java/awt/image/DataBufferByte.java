package java.awt.image;

public class DataBufferByte extends DataBuffer {
    private byte[] data;
    private byte[][] bankData;

    public DataBufferByte(int size) {
        super(TYPE_BYTE, size, 1);
        this.data = new byte[size];
        this.bankData = new byte[][]{data};
    }

    public DataBufferByte(int size, int numBanks) {
        super(TYPE_BYTE, size, numBanks);
        this.bankData = new byte[numBanks][size];
        this.data = bankData[0];
    }

    public DataBufferByte(byte[] dataArray, int size) {
        super(TYPE_BYTE, size, 1);
        this.data = dataArray;
        this.bankData = new byte[][]{dataArray};
    }

    public DataBufferByte(byte[] dataArray, int size, int offset) {
        super(TYPE_BYTE, size, 1);
        this.data = dataArray;
        this.offsets[0] = offset;
        this.bankData = new byte[][]{dataArray};
    }

    public byte[] getData() { return data; }
    public byte[] getData(int bank) { return bankData[bank]; }
    public byte[][] getBankData() { return bankData; }
    public int getElem(int i) { return data[i + offsets[0]] & 0xFF; }
    public int getElem(int bank, int i) { return bankData[bank][i + offsets[bank]] & 0xFF; }
    public void setElem(int i, int val) { data[i + offsets[0]] = (byte) val; }
    public void setElem(int bank, int i, int val) { bankData[bank][i + offsets[bank]] = (byte) val; }
}

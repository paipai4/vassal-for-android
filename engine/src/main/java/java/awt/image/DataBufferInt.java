package java.awt.image;

public class DataBufferInt extends DataBuffer {
    private int[] data;
    private int[][] bankData;

    public DataBufferInt(int size) {
        super(TYPE_INT, size, 1);
        this.data = new int[size];
        this.bankData = new int[][]{data};
    }

    public DataBufferInt(int size, int numBanks) {
        super(TYPE_INT, size, numBanks);
        this.bankData = new int[numBanks][size];
        this.data = bankData[0];
    }

    public DataBufferInt(int[] dataArray, int size) {
        super(TYPE_INT, size, 1);
        this.data = dataArray;
        this.bankData = new int[][]{dataArray};
    }

    public DataBufferInt(int[] dataArray, int size, int offset) {
        super(TYPE_INT, size, 1);
        this.data = dataArray;
        this.offsets[0] = offset;
        this.bankData = new int[][]{dataArray};
    }

    public int[] getData() { return data; }
    public int[] getData(int bank) { return bankData[bank]; }
    public int[][] getBankData() { return bankData; }
    public int getElem(int i) { return data[i + offsets[0]]; }
    public int getElem(int bank, int i) { return bankData[bank][i + offsets[bank]]; }
    public void setElem(int i, int val) { data[i + offsets[0]] = val; }
    public void setElem(int bank, int i, int val) { bankData[bank][i + offsets[bank]] = val; }
}

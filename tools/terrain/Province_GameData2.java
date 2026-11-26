package age.of.civilizations2.jakowski.lukasz;
import java.io.Serializable; import java.util.List;
class Province_GameData2 implements Serializable {
    private static final long serialVersionUID = 0L;
    private int iLevelOfPort; protected int iPort_ShiftX; protected int iPort_ShiftY;
    private List lNeighboringProvinces; private List lNeighboringSeaProvinces;
    private List lPointsX; private List lPointsY; private List lProvinceBorder;
    protected Province_Info_GameData3 provinceInfo;
    List px(){return lPointsX;} List py(){return lPointsY;} List nb(){return lNeighboringProvinces;} List sea(){return lNeighboringSeaProvinces;} int port(){return iLevelOfPort;}
}

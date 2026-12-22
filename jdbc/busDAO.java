import java.sql.*; 
public class busDao {
    public void displayBusInfo()throws Exception{
        String query
        connection con = dbConnection.getConnection();
        Statement st = con.createStatement();
        ResultSet rs=stexecuteQuery(query);
        while(rs.next()){
            System.out.println("Bus No: " +rs.getInt(1));
            if(rs.getInt(2)==0)
                System.out.print("Ac : No ");
            else
                System.out.println("Ac:yes ");
            System.out.println("capacity: "+rsgetInt());
        }

    }
}

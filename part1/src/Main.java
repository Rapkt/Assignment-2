import java.util.List
class data{
    int start;
    int finish;
    int weight;
    data(int start,int finish,int weight){
        this.start = start;
        this.finish = finish;
        this.weight = weight;
    }
}

void main() {



    List<data> Input = new ArrayList<>();
    Input.sort((s1,s2) -> Integer.compare(s1.start,s2.start));


}

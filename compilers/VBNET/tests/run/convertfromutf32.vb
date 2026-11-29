Module ConvertFromUtf32
    Function Main() As Integer
        Console.WriteLine(Char.ConvertFromUtf32(65))
        Console.WriteLine(Char.ConvertFromUtf32(&H3BB))
        Console.WriteLine(Char.ConvertFromUtf32(&H1F600))
        Console.WriteLine(Char.ConvertFromUtf32(&H1F600).Length)
        Dim c As Long = &H1F300
        Console.WriteLine(Char.ConvertFromUtf32(c))
        Try
            Console.WriteLine(Char.ConvertFromUtf32(&HD800))
        Catch ex As ArgumentOutOfRangeException
            Console.WriteLine(ex.Message)
        End Try
        Try
            Console.WriteLine(Char.ConvertFromUtf32(&H110000))
        Catch ex As ArgumentOutOfRangeException
            Console.WriteLine("caught " & ex.ParamName)
        End Try
        Return 0
    End Function
End Module

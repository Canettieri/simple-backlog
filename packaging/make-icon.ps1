param([string]$OutputDirectory = "$PSScriptRoot")
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
function New-RoundedPath([float]$x,[float]$y,[float]$w,[float]$h,[float]$r) {
    $p=New-Object System.Drawing.Drawing2D.GraphicsPath
    $p.AddArc($x,$y,2*$r,2*$r,180,90); $p.AddArc($x+$w-2*$r,$y,2*$r,2*$r,270,90)
    $p.AddArc($x+$w-2*$r,$y+$h-2*$r,2*$r,2*$r,0,90); $p.AddArc($x,$y+$h-2*$r,2*$r,2*$r,90,90); $p.CloseFigure(); return ,$p
}
function New-IconPng([int]$Size) {
    $bitmap=New-Object System.Drawing.Bitmap($Size,$Size,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $graphics=[System.Drawing.Graphics]::FromImage($bitmap)
    try {
        $graphics.SmoothingMode=[System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
        $graphics.Clear([System.Drawing.Color]::Transparent)
        # Approved smiling controller, using the exact 160 x 130 design.
        $scale=$Size/160.0
        $graphics.ScaleTransform($scale,$scale)
        $graphics.TranslateTransform(0,15)
        $navy=[System.Drawing.ColorTranslator]::FromHtml('#232D57')
        $blue=[System.Drawing.ColorTranslator]::FromHtml('#2D62AC')
        $teal=[System.Drawing.ColorTranslator]::FromHtml('#1D989A')
        $cream=[System.Drawing.ColorTranslator]::FromHtml('#F7F7F2')
        $yellow=[System.Drawing.ColorTranslator]::FromHtml('#FCC01A')
        $coral=[System.Drawing.ColorTranslator]::FromHtml('#EB5B2D')
        $creamBrush=[System.Drawing.SolidBrush]::new($cream)
        $yellowBrush=[System.Drawing.SolidBrush]::new($yellow)
        $coralBrush=[System.Drawing.SolidBrush]::new($coral)
        $tealBrush=[System.Drawing.SolidBrush]::new($teal)
        $outline=[System.Drawing.Pen]::new($navy,5)
        $outline.LineJoin=[System.Drawing.Drawing2D.LineJoin]::Round
        $crossOutline=[System.Drawing.Pen]::new($navy,12)
        $crossBlue=[System.Drawing.Pen]::new($blue,6)
        $face=[System.Drawing.Pen]::new($navy,5)
        $smile=[System.Drawing.Pen]::new($navy,4)
        $buttonOutline=[System.Drawing.Pen]::new($navy,3.5)
        foreach($pen in @($crossOutline,$crossBlue,$face,$smile)){
            $pen.StartCap=[System.Drawing.Drawing2D.LineCap]::Round
            $pen.EndCap=[System.Drawing.Drawing2D.LineCap]::Round
        }
        $pad=[System.Drawing.Drawing2D.GraphicsPath]::new()
        # Exact quadratic curves expressed as equivalent cubic Beziers.
        function Add-Q($p,[float]$x0,[float]$y0,[float]$qx,[float]$qy,[float]$x1,[float]$y1){
            $p.AddBezier($x0,$y0,($x0+2*($qx-$x0)/3),($y0+2*($qy-$y0)/3),($x1+2*($qx-$x1)/3),($y1+2*($qy-$y1)/3),$x1,$y1)
        }
        try {
            $pad.StartFigure()
            Add-Q $pad 46 29 28 15 16 41
            $pad.AddLine(16,41,5,89)
            Add-Q $pad 5 89 1 110 21 116
            Add-Q $pad 21 116 40 123 48 97
            $pad.AddLine(48,97,112,97)
            Add-Q $pad 112 97 120 123 139 116
            Add-Q $pad 139 116 159 110 155 89
            $pad.AddLine(155,89,144,41)
            Add-Q $pad 144 41 132 15 114 29
            $pad.AddLine(114,29,46,29)
            $pad.CloseFigure()
            $graphics.FillPath($creamBrush,$pad)
            $graphics.DrawPath($outline,$pad)
            foreach($pen in @($crossOutline,$crossBlue)){
                $graphics.DrawLine($pen,38,47,38,71)
                $graphics.DrawLine($pen,26,59,50,59)
            }
            foreach($btn in @(@{x=117;y=47;b=$yellowBrush},@{x=107;y=65;b=$coralBrush},@{x=127;y=65;b=$tealBrush})){
                $graphics.FillEllipse($btn.b,($btn.x-7),($btn.y-7),14,14)
                $graphics.DrawEllipse($buttonOutline,($btn.x-7),($btn.y-7),14,14)
            }
            $graphics.DrawLine($face,65,48,65,53)
            $graphics.DrawLine($face,95,48,95,53)
            $graphics.DrawBezier($smile,74,56,78,60.6667,82,60.6667,86,56)
        } finally {
            $pad.Dispose()
            foreach($obj in @($creamBrush,$yellowBrush,$coralBrush,$tealBrush,$outline,$crossOutline,$crossBlue,$face,$smile,$buttonOutline)){$obj.Dispose()}
        }
        $stream=New-Object System.IO.MemoryStream;try{$bitmap.Save($stream,[System.Drawing.Imaging.ImageFormat]::Png);return ,($stream.ToArray())}finally{$stream.Dispose()}
    }finally{$graphics.Dispose();$bitmap.Dispose()}
}
$sizes=@(16,24,32,48,64,128,256);$entries=@();foreach($size in $sizes){$bytes=New-IconPng $size;$entries+=@([pscustomobject]@{Size=$size;Bytes=$bytes})}
$png=[byte[]]$entries[-1].Bytes;[IO.File]::WriteAllBytes((Join-Path $OutputDirectory 'app-icon.png'),$png)
$icoPath=Join-Path $OutputDirectory 'SimpleBacklog.ico';$stream=[IO.File]::Open($icoPath,[IO.FileMode]::Create);$writer=New-Object IO.BinaryWriter($stream);try{$writer.Write([uint16]0);$writer.Write([uint16]1);$writer.Write([uint16]$entries.Count);$offset=6+16*$entries.Count;foreach($e in $entries){$dim=if($e.Size -eq 256){0}else{$e.Size};$writer.Write([byte]$dim);$writer.Write([byte]$dim);$writer.Write([byte]0);$writer.Write([byte]0);$writer.Write([uint16]1);$writer.Write([uint16]32);$writer.Write([uint32]$e.Bytes.Length);$writer.Write([uint32]$offset);$offset+=$e.Bytes.Length};foreach($e in $entries){$writer.Write([byte[]]$e.Bytes)}}finally{$writer.Dispose();$stream.Dispose()}

# Synthesizes simple 8-bit mono WAV placeholder sound effects.
# Usage: awk -v out=path -v kind=NAME -f gen_sfx.awk
# Writes a RIFF/WAVE PCM file. Placeholder audio only — swap in real
# clips from freesound.org when available.

function emit(b){ printf "%c", int(b)%256 > out }

# little-endian helpers
function u16(v){ emit(v%256); emit(int(v/256)%256) }
function u32(v){ emit(v%256); emit(int(v/256)%256); emit(int(v/65536)%256); emit(int(v/16777216)%256) }

function header(nsamp,   datalen,byterate){
    datalen = nsamp           # 8-bit mono => 1 byte/sample
    byterate = SR
    printf "RIFF" > out
    u32(36 + datalen)
    printf "WAVE" > out
    printf "fmt " > out
    u32(16)        # subchunk size
    u16(1)         # PCM
    u16(1)         # mono
    u32(SR)        # sample rate
    u32(byterate)  # byte rate
    u16(1)         # block align
    u16(8)         # bits per sample
    printf "data" > out
    u32(datalen)
}

# write one sample, v in [-1,1] -> unsigned 8-bit centered at 128
function smp(v){
    if (v>1) v=1; if (v<-1) v=-1
    emit(int(v*127 + 128))
}

function noise(){ return (rand()*2 - 1) }
function tone(t,f){ return sin(2*PI*f*t) }

BEGIN{
    PI=3.141592653589793
    SR=11025
    srand(7)   # deterministic

    if (kind=="gunshot")      D=0.18
    else if (kind=="reload")  D=0.30
    else if (kind=="footstep")D=0.12
    else if (kind=="hit")     D=0.10
    else if (kind=="death")   D=0.45
    else if (kind=="explosion")D=0.60
    else if (kind=="pickup")  D=0.22
    else if (kind=="enemy_voice")D=0.25
    else if (kind=="victory") D=0.70
    else if (kind=="game_over")D=0.70
    else if (kind=="bg_music")D=4.00
    else D=0.20

    N=int(SR*D)
    header(N)

    for(i=0;i<N;i++){
        t=i/SR
        p=i/N            # progress 0..1
        v=0

        if (kind=="gunshot"){
            env=exp(-18*t)
            v=noise()*env + 0.4*tone(t,90)*exp(-30*t)
        }
        else if (kind=="explosion"){
            env=exp(-5*t)
            v=noise()*env*0.9 + 0.5*tone(t,55)*exp(-4*t)
        }
        else if (kind=="hit"){
            env=exp(-40*t)
            v=noise()*env*0.7 + 0.5*tone(t,400)*env
        }
        else if (kind=="footstep"){
            env=exp(-35*t)
            v=(noise()*0.4 + tone(t,70))*env
        }
        else if (kind=="reload"){
            # two clicks at 0 and ~0.16s
            d1=exp(-60*t); d2=exp(-60*(t-0.16)); if(t<0.16)d2=0
            v=noise()*(d1+d2)
        }
        else if (kind=="death"){
            f=220*(1-0.6*p)
            v=tone(t,f)*exp(-3.5*t)
        }
        else if (kind=="pickup"){
            f=(p<0.5)?660:990
            v=tone(t,f)*exp(-4*t)*0.8
        }
        else if (kind=="enemy_voice"){
            v=tone(t,140)*0.5 + 0.3*tone(t,143)
            v=v*exp(-6*t)
        }
        else if (kind=="victory"){
            # arpeggio C E G C
            seg=int(p*4); f=523
            if(seg==1)f=659; else if(seg==2)f=784; else if(seg==3)f=1046
            v=tone(t,f)*0.6*(0.5+0.5*sin(PI*p))
        }
        else if (kind=="game_over"){
            f=330*(1-0.5*p)
            v=(tone(t,f)+0.4*tone(t,f*1.005))*exp(-1.6*t)*0.7
        }
        else if (kind=="bg_music"){
            # simple looping bass + melody pattern
            beat=int((t*2))%8
            mf=392
            if(beat==0)mf=392; else if(beat==1)mf=440; else if(beat==2)mf=523
            else if(beat==3)mf=440; else if(beat==4)mf=349; else if(beat==5)mf=392
            else if(beat==6)mf=330; else mf=294
            bass=tone(t,98)*0.35
            mel=tone(t,mf)*0.25*(0.5+0.5*sin(2*PI*2*t))
            v=bass+mel
        }
        else {
            v=tone(t,440)*exp(-4*t)
        }

        smp(v*0.9)
    }
    close(out)
}
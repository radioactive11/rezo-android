package com.radioactive11.rezo.ui.home

import com.radioactive11.rezo.data.model.Artist

/**
 * The artists Pick artists opens with: two from each of nine genres, mixed. The server has no list
 * of its own yet, so this is rezo-web's (lib/api/artists/mock.ts, STARTER_IDS): real Apple Music
 * artists, so picking them works with /artists/similar and /artists/follow.
 */
internal object StarterArtists {
    val all: List<Artist> = listOf(
        Artist(amId = "159260351", title = "Taylor Swift", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/6d/67/88/6d67888b-9e7f-53af-7853-0f91d6fd2332/ami_U003aidentity_U003a994af5c375f4c3aa96cd6ced4a700799-2026-09-25T04-00-05.358Z_cropped.png/500x500bb.jpg", genreNames = listOf("Pop")),
        Artist(amId = "1031397873", title = "Dua Lipa", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages122/v4/fc/05/ea/fc05eaef-da77-d1a1-cccd-058d2668beaf/1fbd4b36-578b-4bad-be97-d4910f004da8_ami-identity-6a4cdfcea5ca482d082ae1239048d924-2024-03-13T19-39-37.988Z_cropped.png/500x500bb.jpg", genreNames = listOf("Pop")),
        Artist(amId = "368183298", title = "Kendrick Lamar", image = "https://is1-ssl.mzstatic.com/image/thumb/Features211/v4/3b/c5/74/3bc5742b-0f79-62ed-b2b0-1b91498ed680/mza_5135978652874976668.png/500x500bb.jpg", genreNames = listOf("Hip-Hop/Rap")),
        Artist(amId = "271256", title = "Drake", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages112/v4/1b/71/65/1b716513-b0c1-9c6b-45aa-cbb9198248cc/01607cf1-1d52-43d2-84ce-d6fc1f4a3475_ami-identity-7665599cc626d803af7956b3691905e7-2022-11-30T21-07-19.526Z_cropped.png/500x500bb.jpg", genreNames = listOf("Hip-Hop/Rap")),
        Artist(amId = "62820413", title = "Arctic Monkeys", image = "https://is1-ssl.mzstatic.com/image/thumb/Music122/v4/d9/a6/06/d9a60642-3a9a-c289-326d-9af3928c4784/pr_source.png/500x500bb.jpg", genreNames = listOf("Alternative")),
        Artist(amId = "290242959", title = "Tame Impala", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/e4/03/c3/e403c38b-184c-8366-0c31-654de82aa620/ami-identity-6fb2b215289b5ed092cabce39aada4e2-2025-07-22T16-12-31.093Z_cropped.png/500x500bb.jpg", genreNames = listOf("Alternative")),
        Artist(amId = "1126808565", title = "Bad Bunny", image = "https://is1-ssl.mzstatic.com/image/thumb/Features211/v4/6c/92/d4/6c92d475-7be5-8b7a-a7d8-fdc3d937629e/mza_9478576998108878943.png/500x500bb.jpg", genreNames = listOf("Urbano latino")),
        Artist(amId = "290814601", title = "KAROL G", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/84/8a/4e/848a4e8b-48c7-e3fa-ae20-a42cd4b469a8/ami-identity-d59cbd95617167e768f2dbfe6377cf2e-2026-08-09T23-03-10.005Z_cropped.png/500x500bb.jpg", genreNames = listOf("Urbano latino")),
        Artist(amId = "5468295", title = "Daft Punk", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/29/9e/38/299e3866-673a-4d36-376f-9274a0e45793/ami-identity-7b9f369855a542ba1bc836cd2766ca01-2025-09-01T10-34-14.349Z_cropped.png/500x500bb.jpg", genreNames = listOf("Dance")),
        Artist(amId = "1455262408", title = "Fred again..", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/00/82/ff/0082ff8e-52c7-8eb6-56af-461b102cb516/ami-identity-1a2db2876f619e9b18082e2f4e63737a-2026-07-28T16-09-38.549Z_cropped.png/500x500bb.jpg", genreNames = listOf("Electronic")),
        Artist(amId = "605800394", title = "SZA", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/6e/00/30/6e003069-1d1f-480c-aab8-806892e73877/ami-identity-294a220289779df8e389876bc46ac060-2024-12-20T20-08-51.286Z_cropped.png/500x500bb.jpg", genreNames = listOf("R&B/Soul")),
        Artist(amId = "442122051", title = "Frank Ocean", image = "https://is1-ssl.mzstatic.com/image/thumb/Features126/v4/d8/90/47/d8904782-ec1f-d3fc-a4cb-3efb713c9ac8/mzl.vhdbrgee.jpg/500x500bb.jpg", genreNames = listOf("Pop")),
        Artist(amId = "6906197", title = "Foo Fighters", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/08/8e/17/088e179a-03a2-47fa-8b20-aab943ca366a/ami-identity-115866eca28029d5f95b2429f0ae1db0-2026-02-19T13-40-09.060Z_cropped.png/500x500bb.jpg", genreNames = listOf("Rock")),
        Artist(amId = "889780", title = "Red Hot Chili Peppers", image = "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/da/ed/ef/daedeff5-cbe4-5f7d-3ad0-07a4c560161b/pr_source.png/500x500bb.jpg", genreNames = listOf("Alternative")),
        Artist(amId = "484568188", title = "Arijit Singh", image = "https://is1-ssl.mzstatic.com/image/thumb/Features115/v4/e1/e9/56/e1e956fc-919e-b2c9-924d-a8b54be35d3c/pr_source.png/500x500bb.jpg", genreNames = listOf("Bollywood")),
        Artist(amId = "3249567", title = "A. R. Rahman", image = "https://is1-ssl.mzstatic.com/image/thumb/Features115/v4/33/2b/3d/332b3de7-6f79-bf87-072d-794c1176d9f8/mza_8008578196274844399.png/500x500bb.jpg", genreNames = listOf("Tamil")),
        Artist(amId = "154076564", title = "Kamasi Washington", image = "https://is1-ssl.mzstatic.com/image/thumb/Features125/v4/c2/d4/5c/c2d45c48-0804-7f7b-e719-12098384bfd6/mza_5277204138623214179.png/500x500bb.jpg", genreNames = listOf("Jazz")),
        Artist(amId = "1001750", title = "Norah Jones", image = "https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages116/v4/91/3d/4f/913d4f9a-1d49-b0eb-8505-f4089c4a3952/83554e76-34bf-4ac7-b2d0-092e5515beae_ami-identity-3af22bff7e42e606f3c110cb36b32ea7-2024-01-26T02-04-44.774Z_cropped.png/500x500bb.jpg", genreNames = listOf("Pop")),
    )
}
